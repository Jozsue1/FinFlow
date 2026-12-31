package com.example.data.model

import androidx.annotation.Keep
import androidx.compose.runtime.Immutable
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.PropertyName
import com.google.firebase.firestore.ServerTimestamp
import java.util.Calendar
import java.util.Locale
import java.util.TimeZone
import kotlin.math.round

enum class TransactionType {
    INCOME,
    EXPENSE
}

enum class CategoryType {
    POS,
    INVESTMENT,
    CUSTOM
}

enum class PaymentStatus {
    PAID,
    PENDING
}

enum class PaymentPlanFrequency(val label: String) {
    NONE("Pago único"),
    WEEKLY("Semanal"),
    BIWEEKLY("Quincenal"),
    MONTHLY("Mensual")
}

enum class FlexiblePaymentFrequency(
    val label: String,
    val shortLabel: String,
    val periodCoveredLabel: String,
    val description: String
) {
    NONE(
        label = "Sin frecuencia (Libre)",
        shortLabel = "Libre",
        periodCoveredLabel = "",
        description = "Los controles rápidos siempre se muestran en la vista principal"
    ),
    DAILY(
        label = "Diario",
        shortLabel = "Diario",
        periodCoveredLabel = "Hoy cubierto",
        description = "Al menos 1 abono al día; oculta botones rápidos al cubrir hoy"
    ),
    WEEKLY(
        label = "Semanal",
        shortLabel = "Semanal",
        periodCoveredLabel = "Semana cubierta",
        description = "Al menos 1 abono por semana; oculta botones rápidos al cubrir la semana"
    ),
    BIWEEKLY(
        label = "Quincenal",
        shortLabel = "Quincenal",
        periodCoveredLabel = "Quincena cubierta",
        description = "Al menos 1 abono por quincena (1–15 / 16–fin de mes)"
    ),
    MONTHLY(
        label = "Mensual",
        shortLabel = "Mensual",
        periodCoveredLabel = "Mes cubierto",
        description = "Al menos 1 abono por mes calendario"
    );

    fun toPlanFrequency(): PaymentPlanFrequency = when (this) {
        WEEKLY -> PaymentPlanFrequency.WEEKLY
        BIWEEKLY -> PaymentPlanFrequency.BIWEEKLY
        MONTHLY -> PaymentPlanFrequency.MONTHLY
        DAILY, NONE -> PaymentPlanFrequency.NONE
    }

    companion object {
        fun fromNameOrNull(raw: String?): FlexiblePaymentFrequency? {
            if (raw.isNullOrBlank()) return null
            return entries.firstOrNull { it.name.equals(raw.trim(), ignoreCase = true) }
        }
    }
}

enum class PaymentPlanStatus {
    ACTIVE,
    COMPLETED,
    PAID
}

enum class FinancialAccountType(val label: String) {
    CASH("Efectivo"),
    WALLET("Cartera"),
    PETTY_CASH("Caja Chica"),
    BANK("Banco"),
    DIGITAL("Cuenta Digital"),
    CUSTOM("Personalizada")
}

enum class TrafficLightStatus {
    GREEN,
    RED,
    TODAY_PENDING,
    INACTIVE,
    NON_WORKING
}

@Immutable
data class DayTrafficLightIndicator(
    val dayOfWeekCalendar: Int,
    val shortLabel: String, // "Lun", "Mar", "Mié", "Jue", "Vie", "Sáb"
    val dateMillis: Long,
    val status: TrafficLightStatus,
    val contributedAmount: Double = 0.0,
    val isToday: Boolean = false
)

@Immutable
@IgnoreExtraProperties
data class LedgerTransaction(
    @DocumentId val id: String = "",
    val userId: String = "",
    val type: String = TransactionType.INCOME.name,
    val dateMillis: Long = 0L,
    val year: Long = 2026L,
    val weekOfYear: Long = 1L,
    val category: String = "",
    val categoryType: String = CategoryType.CUSTOM.name,
    val amount: Double = 0.0,
    val grossAmount: Double = 0.0,
    val deductedExpenseAmount: Double = 0.0,
    val gorditasSold: Long = 0L,
    val posId: String = "",
    val posName: String = "",
    val posUnitPrice: Double = 0.0,
    val linkedExpenseReason: String = "",
    val linkedExpenseId: String = "",
    val productId: String = "",
    val productName: String = "",
    val productUnit: String = "",
    val productQuantity: Double = 0.0,
    val productUnitPrice: Double = 0.0,
    val paymentStatus: String = PaymentStatus.PAID.name,
    val reason: String = "",
    val details: String = "",
    val vehicleId: String = "",
    val vehicleName: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val isFromWhatsApp: Boolean
        get() = details.contains("[WhatsApp]", ignoreCase = true) ||
            details.contains("WhatsApp", ignoreCase = true) ||
            details.contains("[WA]", ignoreCase = true) ||
            details.startsWith("[Enviadas:", ignoreCase = true) ||
            details.contains("registrado por mensaje", ignoreCase = true) ||
            details.contains("Asistente WhatsApp", ignoreCase = true) ||
            (reason.startsWith("Venta: ", ignoreCase = true) &&
                (reason.contains("pzas ", ignoreCase = true) || reason.contains("vendidas de ", ignoreCase = true)))

    fun toCreateMap(authenticatedUserId: String): Map<String, Any> {
        val (computedYear, computedWeek) = computeYearAndWeek(dateMillis)
        val base = linkedMapOf<String, Any>(
            "userId" to authenticatedUserId,
            "type" to type,
            "dateMillis" to dateMillis,
            "year" to (if (year > 0) year else computedYear),
            "weekOfYear" to (if (weekOfYear > 0) weekOfYear else computedWeek),
            "category" to category.trim().ifBlank { "General" }.take(100),
            "categoryType" to categoryType,
            "amount" to amount.coerceAtLeast(0.0),
            "grossAmount" to grossAmount.coerceAtLeast(0.0),
            "deductedExpenseAmount" to deductedExpenseAmount.coerceAtLeast(0.0),
            "gorditasSold" to gorditasSold.coerceAtLeast(0L),
            "posId" to posId.take(128),
            "posName" to posName.take(100),
            "posUnitPrice" to posUnitPrice.coerceAtLeast(0.0),
            "linkedExpenseReason" to linkedExpenseReason.trim().take(200),
            "linkedExpenseId" to linkedExpenseId.take(128),
            "productId" to productId.take(128),
            "productName" to productName.take(100),
            "productUnit" to productUnit.take(30),
            "productQuantity" to productQuantity.coerceAtLeast(0.0),
            "productUnitPrice" to productUnitPrice.coerceAtLeast(0.0),
            "paymentStatus" to paymentStatus,
            "reason" to reason.trim().take(200),
            "details" to details.trim().take(500),
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp()
        )
        if (vehicleId.isNotBlank()) {
            base["vehicleId"] = vehicleId.trim().take(128)
        }
        if (vehicleName.isNotBlank()) {
            base["vehicleName"] = vehicleName.trim().take(120)
        }
        return base
    }

    fun findMatchingPos(pointsOfSale: List<PointOfSale>): PointOfSale? {
        if (pointsOfSale.isEmpty()) return null
        return pointsOfSale.firstOrNull { pos ->
            (posId.isNotBlank() && pos.id == posId) ||
                (posName.isNotBlank() && pos.name.equals(posName.trim(), ignoreCase = true)) ||
                (category.isNotBlank() && pos.name.equals(category.trim(), ignoreCase = true))
        }
    }

    fun isPosSaleTransaction(pointsOfSale: List<PointOfSale> = emptyList()): Boolean {
        if (!type.equals(TransactionType.INCOME.name, ignoreCase = true)) return false
        if (categoryType.equals(CategoryType.POS.name, ignoreCase = true)) return true
        if (posName.isNotBlank() || posId.isNotBlank()) return true
        if (gorditasSold > 0L || posUnitPrice > 0.0) return true
        if (findMatchingPos(pointsOfSale) != null) return true
        if (
            details.contains("[Enviadas:", ignoreCase = true) ||
            details.contains("Quedaron:", ignoreCase = true) ||
            details.contains("Almuerzo:", ignoreCase = true) ||
            details.contains("Vendidas:", ignoreCase = true) ||
            details.contains("Restantes:", ignoreCase = true) ||
            details.contains("gorditas ×", ignoreCase = true) ||
            details.contains("piezas ×", ignoreCase = true)
        ) return true
        if (
            reason.startsWith("Venta PV:", ignoreCase = true) ||
            reason.startsWith("Venta:", ignoreCase = true)
        ) return true
        return false
    }

    fun resolvePosUnitPrice(pointsOfSale: List<PointOfSale> = emptyList()): Double {
        if (posUnitPrice > 0.0) return posUnitPrice
        val matched = findMatchingPos(pointsOfSale)
        if (matched != null && matched.sellingPrice > 0.0) return matched.sellingPrice
        val baseTotal = if (grossAmount > 0.0) grossAmount else (amount + deductedExpenseAmount).coerceAtLeast(0.0)
        if (gorditasSold > 0L && baseTotal > 0.0) {
            return kotlin.math.round((baseTotal / gorditasSold.toDouble()) * 100.0) / 100.0
        }
        return pointsOfSale.firstOrNull { it.sellingPrice > 0.0 }?.sellingPrice ?: 0.0
    }

    fun parsePosPieceBreakdown(fallbackUnitPrice: Double = 0.0): PosPieceBreakdown {
        val raw = details.trim()
        val sentMatch = SENT_PIECES_REGEX.find(raw)
        val lunchMatch = LUNCH_PIECES_REGEX.find(raw)
        val leftoverMatch = LEFTOVER_PIECES_REGEX.find(raw)
        val legacyTotalMatch = LEGACY_TOTAL_REGEX.find(raw)
        val legacyRemainingMatch = LEGACY_REMAINING_REGEX.find(raw)

        val parsedLunch = lunchMatch?.groupValues?.getOrNull(1)?.toLongOrNull()?.coerceAtLeast(0L) ?: 0L
        val parsedLeftover = (leftoverMatch?.groupValues?.getOrNull(1)?.toLongOrNull()
            ?: legacyRemainingMatch?.groupValues?.getOrNull(1)?.toLongOrNull()
            ?: 0L).coerceAtLeast(0L)

        val effectivePrice = if (posUnitPrice > 0.0) posUnitPrice else fallbackUnitPrice
        val effectiveBaseAmount = if (grossAmount > 0.0) grossAmount else (amount + deductedExpenseAmount).coerceAtLeast(0.0)
        val inferredSoldFromAmounts = if (gorditasSold > 0L) {
            gorditasSold
        } else if (effectivePrice > 0.0 && effectiveBaseAmount > 0.0) {
            kotlin.math.round(effectiveBaseAmount / effectivePrice).toLong().coerceAtLeast(0L)
        } else {
            0L
        }

        val explicitDelivered = sentMatch?.groupValues?.getOrNull(1)?.toLongOrNull()
            ?: legacyTotalMatch?.groupValues?.getOrNull(1)?.toLongOrNull()
        val resolvedDelivered = (explicitDelivered ?: (inferredSoldFromAmounts + parsedLeftover + parsedLunch))
            .coerceAtLeast(parsedLeftover + parsedLunch)
        val resolvedSold = (resolvedDelivered - parsedLeftover - parsedLunch).coerceAtLeast(0L)

        val strippedNotes = raw
            .let { BRACKET_BREAKDOWN_REGEX.replace(it, "") }
            .let { AUTO_EXPENSE_SEGMENT_REGEX.replace(it, "") }
            .let { SUNDAY_CONSIGNMENT_SEGMENT_REGEX.replace(it, "") }
            .let { AUTO_SUMMARY_REGEX.replace(it, "") }
            .let { LEGACY_PARENS_REGEX.replace(it, "") }
            .let { WHATSAPP_TAG_REGEX.replace(it, "") }
            .trim()
            .trimStart('|', '•', '-', ' ')
            .trimEnd('|', '•', '-', ' ')
            .trim()

        return PosPieceBreakdown(
            deliveredPieces = resolvedDelivered,
            leftoverPieces = parsedLeftover,
            lunchPieces = parsedLunch,
            soldPieces = resolvedSold,
            userNotes = strippedNotes
        )
    }

    companion object {
        private val SENT_PIECES_REGEX = Regex("""\[Enviadas:\s*(\d+)""", RegexOption.IGNORE_CASE)
        private val LUNCH_PIECES_REGEX = Regex("""Almuerzo:\s*(\d+)""", RegexOption.IGNORE_CASE)
        private val LEFTOVER_PIECES_REGEX = Regex("""Quedaron:\s*(\d+)""", RegexOption.IGNORE_CASE)
        private val BRACKET_BREAKDOWN_REGEX = Regex("""\[Enviadas:[^\]]*\]\s*""", RegexOption.IGNORE_CASE)
        private val AUTO_EXPENSE_SEGMENT_REGEX = Regex(
            """(?:[•|]\s*)?(?:Gasto(?:\s+descontado)?|Descuento)\s*(?:\([^)]*\))?\s*:\s*-?\$?[\d,]+(?:\.\d+)?\s*(?:\|\s*Total\s+recibido:\s*\$?[\d,]+(?:\.\d+)?)?""",
            RegexOption.IGNORE_CASE
        )
        private val SUNDAY_CONSIGNMENT_SEGMENT_REGEX = Regex(
            """(?:[•|]\s*)?Consignaci[oó]n\s+Dom\s*\([^)]*\)""",
            RegexOption.IGNORE_CASE
        )
        private val WHATSAPP_TAG_REGEX = Regex("""\[WhatsApp\]\s*""", RegexOption.IGNORE_CASE)
        private val LEGACY_TOTAL_REGEX = Regex("""Total:\s*(\d+)\s*-""", RegexOption.IGNORE_CASE)
        private val LEGACY_REMAINING_REGEX = Regex("""Restantes:\s*(\d+)""", RegexOption.IGNORE_CASE)
        private val LEGACY_PARENS_REGEX = Regex("""\(?Total:\s*\d+\s*-\s*Restantes:\s*\d+\s*=\s*\d+\s*vendidas\)?""", RegexOption.IGNORE_CASE)
        private val AUTO_SUMMARY_REGEX = Regex("""Venta(?:\s+bruta)?\s*:.*$""", RegexOption.IGNORE_CASE)

        fun isColoniaPosName(vararg candidates: String): Boolean {
            return candidates.any { raw ->
                val norm = raw.trim().lowercase(Locale.ROOT)
                    .replace("á", "a")
                    .replace("é", "e")
                    .replace("í", "i")
                    .replace("ó", "o")
                    .replace("ú", "u")
                    .removePrefix("la ")
                    .removePrefix("el ")
                    .removePrefix("punto ")
                    .trim()
                norm in setOf("colonia", "colona", "colina", "colo")
            }
        }

        fun formatPosDetailsTag(
            deliveredPieces: Long,
            leftoverPieces: Long,
            lunchPieces: Long,
            soldPieces: Long,
            extraNotes: String = "",
            deductedExpenseAmount: Double = 0.0,
            deductedExpenseReason: String = "",
            sundaySupplierAmount: Double = 0.0
        ): String {
            val safeDelivered = deliveredPieces.coerceAtLeast(0L)
            val safeLunch = lunchPieces.coerceAtLeast(0L)
            val safeLeftover = leftoverPieces.coerceAtLeast(0L)
            val safeSold = soldPieces.coerceAtLeast(0L)
            val safeDeducted = deductedExpenseAmount.coerceAtLeast(0.0)
            val safeSundaySupplier = sundaySupplierAmount.coerceAtLeast(0.0)
            val cleanExpenseReason = deductedExpenseReason.trim()
            val cleanNotes = extraNotes
                .let { BRACKET_BREAKDOWN_REGEX.replace(it, "") }
                .let { AUTO_EXPENSE_SEGMENT_REGEX.replace(it, "") }
                .let { SUNDAY_CONSIGNMENT_SEGMENT_REGEX.replace(it, "") }
                .let { AUTO_SUMMARY_REGEX.replace(it, "") }
                .let { LEGACY_PARENS_REGEX.replace(it, "") }
                .let { WHATSAPP_TAG_REGEX.replace(it, "") }
                .trim()
                .trimStart('|', '•', '-', ' ')
                .trimEnd('|', '•', '-', ' ')
                .trim()

            return buildString {
                append("[Enviadas: $safeDelivered")
                if (safeLunch > 0L) append(" | Almuerzo: $safeLunch")
                if (safeLeftover > 0L) append(" | Quedaron: $safeLeftover")
                append(" | Vendidas: $safeSold]")
                if (safeSundaySupplier > 0.009) {
                    val fmtSup = if (safeSundaySupplier % 1.0 == 0.0) {
                        String.format(Locale.US, "%,d", safeSundaySupplier.toLong())
                    } else {
                        String.format(Locale.US, "%,.2f", safeSundaySupplier)
                    }
                    append(" • Consignación Dom (Proveedor: $$fmtSup)")
                }
                if (safeDeducted > 0.009) {
                    val fmtAmt = if (safeDeducted % 1.0 == 0.0) {
                        String.format(Locale.US, "%,d", safeDeducted.toLong())
                    } else {
                        String.format(Locale.US, "%,.2f", safeDeducted)
                    }
                    val reasonPart = if (cleanExpenseReason.isNotBlank()) " ($cleanExpenseReason)" else ""
                    append(" • Gasto$reasonPart: -$$fmtAmt")
                }
                if (cleanNotes.isNotBlank()) {
                    append(" • $cleanNotes")
                }
            }.take(500)
        }

        private val ISO_WEEK_CAL_TL = object : ThreadLocal<Calendar>() {
            override fun initialValue(): Calendar = Calendar.getInstance(Locale.US).apply {
                firstDayOfWeek = Calendar.MONDAY
                minimalDaysInFirstWeek = 4
            }
        }

        fun computeYearAndWeek(dateMillis: Long): Pair<Long, Long> {
            val normalized = PaymentPlan.normalizeCalendarDateMillis(dateMillis)
            val cal = ISO_WEEK_CAL_TL.get()!!.apply {
                timeInMillis = if (normalized > 0L) normalized else System.currentTimeMillis()
            }
            val weekYear = cal.weekYear.toLong()
            val week = cal.get(Calendar.WEEK_OF_YEAR).toLong().coerceIn(1L, 53L)
            return weekYear to week
        }
    }
}

@Immutable
data class PosPieceBreakdown(
    val deliveredPieces: Long,
    val leftoverPieces: Long,
    val lunchPieces: Long,
    val soldPieces: Long,
    val userNotes: String
)

@Immutable
@IgnoreExtraProperties
data class LedgerCategory(
    @DocumentId val id: String = "",
    val userId: String = "",
    val name: String = "",
    val type: String = TransactionType.INCOME.name,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun toCreateMap(authenticatedUserId: String): Map<String, Any> = mapOf(
        "userId" to authenticatedUserId,
        "name" to name.trim().take(80),
        "type" to type,
        "createdAt" to FieldValue.serverTimestamp(),
        "updatedAt" to FieldValue.serverTimestamp()
    )
}

@Immutable
@IgnoreExtraProperties
data class PointOfSale(
    @DocumentId val id: String = "",
    val userId: String = "",
    val name: String = "",
    val sellingPrice: Double = 0.0,
    val lunchPieces: Long = 0L,
    @get:PropertyName("isActive") val isActive: Boolean = true,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun toCreateMap(authenticatedUserId: String): Map<String, Any> = mapOf(
        "userId" to authenticatedUserId,
        "name" to name.trim().take(100),
        "sellingPrice" to sellingPrice,
        "lunchPieces" to lunchPieces.coerceIn(0L, 50L),
        "isActive" to isActive,
        "createdAt" to FieldValue.serverTimestamp(),
        "updatedAt" to FieldValue.serverTimestamp()
    )
}

@Immutable
@IgnoreExtraProperties
data class InvestmentProduct(
    @DocumentId val id: String = "",
    val userId: String = "",
    val name: String = "",
    val unit: String = "kg", // "kg", "pieza", "bulto", "paquete", "litros", "venta_libre"
    val pricePerUnit: Double = 0.0,
    val category: String = "Inversión",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val isFreeSale: Boolean
        get() = isFreeSaleUnit(unit)

    fun toCreateMap(authenticatedUserId: String): Map<String, Any> = mapOf(
        "userId" to authenticatedUserId,
        "name" to name.trim().take(100),
        "unit" to unit.trim().ifBlank { "kg" }.take(30),
        "pricePerUnit" to pricePerUnit,
        "category" to category.trim().ifBlank { "Inversión" }.take(80),
        "createdAt" to FieldValue.serverTimestamp(),
        "updatedAt" to FieldValue.serverTimestamp()
    )

    companion object {
        private val FREE_SALE_UNITS = setOf("venta_libre", "venta libre", "ventalibre", "libre")
        fun isFreeSaleUnit(rawUnit: String): Boolean {
            return rawUnit.trim().lowercase() in FREE_SALE_UNITS
        }
    }
}

@Immutable
@IgnoreExtraProperties
data class PaymentPlan(
    @DocumentId val id: String = "",
    val userId: String = "",
    val name: String = "",
    val displayLabel: String = "",
    val groupId: String = "",
    val startDateMillis: Long = 0L,
    val dueDateMillis: Long = 0L,
    val isRecurring: Boolean = false,
    val frequency: String = PaymentPlanFrequency.NONE.name,
    val installmentNumber: Long = 1L,
    val totalInstallments: Long = 1L,
    val totalAmount: Double = 0.0,
    val paidAmount: Double = 0.0,
    val status: String = PaymentPlanStatus.ACTIVE.name,
    val paidFromAccountId: String = "",
    val paidFromAccountName: String = "",
    val paidAtMillis: Long = 0L,
    val hasReceipt: Boolean = false,
    val walletFolderSlot: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun toCreateMap(authenticatedUserId: String): Map<String, Any> {
        val base = mutableMapOf<String, Any>(
            "userId" to authenticatedUserId,
            "name" to name.trim().take(120),
            "displayLabel" to displayLabel.trim().take(160),
            "groupId" to groupId.trim().take(128),
            "startDateMillis" to normalizeCalendarDateMillis(startDateMillis).coerceAtLeast(0L),
            "dueDateMillis" to normalizeCalendarDateMillis(dueDateMillis).coerceAtLeast(0L),
            "isRecurring" to isRecurring,
            "frequency" to frequency,
            "installmentNumber" to installmentNumber.coerceIn(1L, 1000L),
            "totalInstallments" to totalInstallments.coerceIn(1L, 1000L),
            "totalAmount" to totalAmount.coerceAtLeast(0.01),
            "paidAmount" to paidAmount.coerceAtLeast(0.0),
            "status" to status,
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp()
        )
        if (paidFromAccountId.isNotBlank()) {
            base["paidFromAccountId"] = paidFromAccountId.trim().take(128)
        }
        if (paidFromAccountName.isNotBlank()) {
            base["paidFromAccountName"] = paidFromAccountName.trim().take(100)
        }
        if (paidAtMillis > 0L) {
            base["paidAtMillis"] = paidAtMillis
        }
        if (hasReceipt) {
            base["hasReceipt"] = true
        }
        val normalizedFolderSlot = normalizeWalletFolderSlot(walletFolderSlot)
        if (normalizedFolderSlot.isNotEmpty()) {
            base["walletFolderSlot"] = normalizedFolderSlot
        }
        return base
    }

    val normalizedWalletFolderSlot: String
        get() = normalizeWalletFolderSlot(walletFolderSlot)

    val walletFolderSortIndex: Int
        get() = walletFolderSlotSortIndex(walletFolderSlot)

    val isValePlan: Boolean
        get() = isValePlanName(name = name, displayLabel = displayLabel)

    val isNeloPlan: Boolean
        get() = isNeloPlanName(name = name, displayLabel = displayLabel)

    val isFlexibleMinimumPlan: Boolean
        get() = groupId.startsWith(FLEX_MIN_GROUP_PREFIX, ignoreCase = true)

    val minimumContributionAmount: Double
        get() = decodeFlexibleMinimumAmount(groupId)

    val flexiblePaymentFrequency: FlexiblePaymentFrequency
        get() = if (isFlexibleMinimumPlan) {
            decodeFlexiblePaymentFrequency(groupId, frequency)
        } else {
            FlexiblePaymentFrequency.NONE
        }

    val flexibleWeekStartDayOfWeek: Int
        get() = if (isFlexibleMinimumPlan) {
            decodeFlexibleWeekStartDayOfWeek(
                rawGroupId = groupId,
                planName = name,
                displayLabel = displayLabel
            )
        } else {
            Calendar.MONDAY
        }

    data class ExistingMotivoMatch(
        val suggestedGroupName: String,
        val matchedPlanBaseNames: List<String>
    )

    companion object {
        val WALLET_FOLDER_SLOTS: List<String> = (1..14).map { "A$it" }
        private val WALLET_FOLDER_SLOT_REGEX = Regex("""^A([1-9]|1[0-4])$""")
        private val VALE_WORD_REGEX = Regex("""(^|[\s\-_/(\[])vales?($|[\s\-_/)\]])""", RegexOption.IGNORE_CASE)
        private val NELO_WORD_REGEX = Regex("""(^|[\s\-_/(\[])nelos?($|[\s\-_/)\]])""", RegexOption.IGNORE_CASE)
        private val INSTALLMENT_SUFFIX_REGEX = Regex("""[\s&]*\[\s*(\d+)\s*/\s*(\d+)\s*\]""")
        private val TRAILING_NUMBER_REGEX = Regex("""(?:\s+#?\d+|\s*-\s*\d+)+$""")
        private val MOTIVO_STOP_WORDS = setOf(
            "de", "del", "la", "el", "los", "las", "un", "una", "unos", "unas",
            "para", "por", "con", "sin", "en", "al", "y", "o",
            "pago", "pagos", "plan", "planes", "cuenta", "cuentas", "cuota", "cuotas",
            "abono", "abonos", "mensual", "semanal", "quincenal", "mes", "semana",
            "credito", "prestamo"
        )

        fun normalizeWalletFolderSlot(raw: String?): String {
            val cleaned = raw?.trim()?.uppercase(Locale.ROOT).orEmpty()
            return if (WALLET_FOLDER_SLOT_REGEX.matches(cleaned)) cleaned else ""
        }

        fun walletFolderSlotSortIndex(raw: String?): Int {
            val normalized = normalizeWalletFolderSlot(raw)
            if (normalized.isEmpty()) return Int.MAX_VALUE
            return normalized.removePrefix("A").toIntOrNull() ?: Int.MAX_VALUE
        }

        fun normalizeMotivoText(raw: String): String = raw.trim().lowercase(Locale.ROOT)
            .replace("á", "a")
            .replace("é", "e")
            .replace("í", "i")
            .replace("ó", "o")
            .replace("ú", "u")
            .replace("ü", "u")
            .replace(INSTALLMENT_SUFFIX_REGEX, "")
            .replace(Regex("""[^\p{L}\p{N}\s]"""), " ")
            .replace(Regex("\\s+"), " ")
            .trim()

        fun isValePlanName(name: String, displayLabel: String = ""): Boolean {
            val combined = "${normalizeMotivoText(name)} ${normalizeMotivoText(displayLabel)}".trim()
            if (combined.isBlank()) return false
            return VALE_WORD_REGEX.containsMatchIn(combined)
        }

        fun isNeloPlanName(name: String, displayLabel: String = ""): Boolean {
            val combined = "${normalizeMotivoText(name)} ${normalizeMotivoText(displayLabel)}".trim()
            if (combined.isBlank()) return false
            return NELO_WORD_REGEX.containsMatchIn(combined)
        }

        fun matchesGroupKeyword(planName: String, displayLabel: String, groupKeyword: String): Boolean {
            val normKeyword = normalizeMotivoText(groupKeyword)
            if (normKeyword.length < 2) return false
            val combined = "${normalizeMotivoText(planName)} ${normalizeMotivoText(displayLabel)}".trim()
            if (combined.isBlank()) return false
            val escaped = Regex.escape(normKeyword)
            val wordBoundaryRegex = Regex("""(^|\s)$escaped(\s|$)""")
            return wordBoundaryRegex.containsMatchIn(combined)
        }

        /**
         * Resolves the card group title for "Cuentas Listas" if the plan matches a built-in
         * group ("Vales", "Nelo") or a user-approved custom group keyword. Returns null if ungrouped.
         */
        fun resolveReadyAccountGroupLabel(
            name: String,
            displayLabel: String = "",
            customGroupLabels: Collection<String> = emptyList()
        ): String? {
            if (isValePlanName(name, displayLabel)) return "Vales"
            if (isNeloPlanName(name, displayLabel)) return "Nelo"
            val sortedCustom = customGroupLabels
                .map { it.trim() }
                .filter { it.isNotBlank() }
                .sortedByDescending { it.length }
            for (customLabel in sortedCustom) {
                if (matchesGroupKeyword(name, displayLabel, customLabel)) {
                    return customLabel
                }
            }
            return null
        }

        fun extractBasePlanTitle(plan: PaymentPlan): String {
            val raw = plan.name.trim().ifBlank { plan.displayLabel.trim() }
            return INSTALLMENT_SUFFIX_REGEX.replace(raw, "").trim().ifBlank { raw }
        }

        private fun formatGroupDisplayTitle(raw: String): String {
            return raw.trim()
                .split(Regex("\\s+"))
                .filter { it.isNotBlank() }
                .joinToString(" ") { token ->
                    token.replaceFirstChar { ch ->
                        if (ch.isLowerCase()) ch.titlecase(Locale.getDefault()) else ch.toString()
                    }
                }
        }

        /**
         * Checks whether [newPlanName] matches the motivo of any already registered plan in
         * [existingPlans], skipping plans that already match an active built-in or custom group.
         */
        fun findMatchingExistingMotivo(
            newPlanName: String,
            existingPlans: List<PaymentPlan>,
            customGroupLabels: Collection<String> = emptyList()
        ): ExistingMotivoMatch? {
            val trimmedNew = newPlanName.trim()
            if (trimmedNew.length < 2) return null

            // Already belongs to an active group (Vales, Nelo, or existing custom group)
            if (resolveReadyAccountGroupLabel(trimmedNew, trimmedNew, customGroupLabels) != null) {
                return null
            }

            val normNew = normalizeMotivoText(trimmedNew)
            if (normNew.isBlank()) return null
            val normNewRoot = TRAILING_NUMBER_REGEX.replace(normNew, "").trim()
            val newTokens = normNewRoot
                .split(" ")
                .filter { it.length >= 3 && !it.all { ch -> ch.isDigit() } && it !in MOTIVO_STOP_WORDS }

            val uniqueExistingBases = existingPlans
                .map { extractBasePlanTitle(it) }
                .filter { it.isNotBlank() }
                .distinctBy { normalizeMotivoText(it) }

            if (uniqueExistingBases.isEmpty()) return null

            // 1. Strongest match: exact root match after stripping trailing numbers (e.g. "Coppel 1" & "Coppel 2", "Kueski" & "Kueski 2")
            if (normNewRoot.length >= 3) {
                val rootMatches = uniqueExistingBases.filter { base ->
                    val normBase = normalizeMotivoText(base)
                    val normBaseRoot = TRAILING_NUMBER_REGEX.replace(normBase, "").trim()
                    normBaseRoot == normNewRoot ||
                        matchesGroupKeyword(base, base, normNewRoot) ||
                        (normBaseRoot.length >= 3 && matchesGroupKeyword(trimmedNew, trimmedNew, normBaseRoot))
                }
                if (rootMatches.isNotEmpty()) {
                    val shortestMatchingRoot = (listOf(normNewRoot) + rootMatches.map {
                        TRAILING_NUMBER_REGEX.replace(normalizeMotivoText(it), "").trim()
                    }).filter { it.length >= 3 }.minByOrNull { it.length } ?: normNewRoot
                    return ExistingMotivoMatch(
                        suggestedGroupName = formatGroupDisplayTitle(shortestMatchingRoot),
                        matchedPlanBaseNames = rootMatches
                    )
                }
            }

            // 2. Shared meaningful keyword match (e.g. "Coppel Celular" & "Coppel Tenis" -> "Coppel")
            if (newTokens.isEmpty()) return null
            var bestKeyword: String? = null
            var bestMatchedBases: List<String> = emptyList()

            for (token in newTokens) {
                val matched = uniqueExistingBases.filter { base ->
                    matchesGroupKeyword(base, base, token)
                }
                if (matched.isNotEmpty()) {
                    val isBetter = bestKeyword == null ||
                        matched.size > bestMatchedBases.size ||
                        (matched.size == bestMatchedBases.size && token.length > bestKeyword.length)
                    if (isBetter) {
                        bestKeyword = token
                        bestMatchedBases = matched
                    }
                }
            }

            val chosenKeyword = bestKeyword ?: return null
            return ExistingMotivoMatch(
                suggestedGroupName = formatGroupDisplayTitle(chosenKeyword),
                matchedPlanBaseNames = bestMatchedBases
            )
        }

        fun rebuildDisplayLabelForRename(plan: PaymentPlan, newBaseName: String): String {
            val cleanBase = newBaseName.trim().take(120).ifBlank { "Plan" }
            val existingText = plan.displayLabel.ifBlank { plan.name }
            val bracketMatch = INSTALLMENT_SUFFIX_REGEX.find(existingText)
            if (bracketMatch != null) {
                val idx = bracketMatch.groupValues.getOrNull(1)?.toIntOrNull()
                    ?: plan.installmentNumber.toInt().coerceAtLeast(1)
                val total = bracketMatch.groupValues.getOrNull(2)?.toIntOrNull()
                    ?: plan.totalInstallments.toInt().coerceAtLeast(1)
                return formatInstallmentLabel(cleanBase, idx, total).take(160)
            }
            if (plan.isRecurring || plan.totalInstallments > 1L || plan.installmentNumber > 1L) {
                return formatInstallmentLabel(
                    planName = cleanBase,
                    installmentIndex = plan.installmentNumber.toInt().coerceAtLeast(1),
                    totalInstallments = plan.totalInstallments.toInt().coerceAtLeast(1)
                ).take(160)
            }
            return cleanBase.take(160)
        }

        const val FLEX_MIN_GROUP_PREFIX = "flexmin_"
        private val FLEX_MIN_REGEX = Regex("""^flexmin_([0-9]+(?:\.[0-9]+)?)_""", RegexOption.IGNORE_CASE)
        private val FLEX_MIN_FULL_PREFIX_REGEX = Regex(
            """^flexmin_([0-9]+(?:\.[0-9]+)?)_(?:f(NONE|DAILY|WEEKLY|BIWEEKLY|MONTHLY)_)?(?:w([1-7])_)?""",
            RegexOption.IGNORE_CASE
        )

        fun isCadenaDeOroPlanName(planName: String, displayLabel: String = ""): Boolean {
            fun norm(raw: String): String = raw.trim().lowercase(Locale.ROOT)
                .replace("á", "a")
                .replace("é", "e")
                .replace("í", "i")
                .replace("ó", "o")
                .replace("ú", "u")
                .replace(Regex("\\s+"), " ")
            val combined = "${norm(planName)} ${norm(displayLabel)}"
            return combined.contains("cadena de oro") || combined.contains("cadena oro")
        }

        fun shortDayOfWeekLabel(dayOfWeek: Int): String = when (dayOfWeek) {
            Calendar.SUNDAY -> "Dom"
            Calendar.MONDAY -> "Lun"
            Calendar.TUESDAY -> "Mar"
            Calendar.WEDNESDAY -> "Mié"
            Calendar.THURSDAY -> "Jue"
            Calendar.FRIDAY -> "Vie"
            Calendar.SATURDAY -> "Sáb"
            else -> "Lun"
        }

        fun encodeFlexibleMinimumGroupId(
            minAmount: Double,
            uniqueId: String,
            frequency: FlexiblePaymentFrequency = FlexiblePaymentFrequency.NONE,
            weekStartDayOfWeek: Int? = null
        ): String {
            val cleanMin = minAmount.coerceAtLeast(1.0)
            val formattedMin = if (cleanMin % 1.0 == 0.0) {
                cleanMin.toLong().toString()
            } else {
                String.format(Locale.US, "%.2f", cleanMin)
            }
            val cleanUnique = uniqueId.trim().ifBlank { "plan" }
            val freqSegment = if (frequency == FlexiblePaymentFrequency.NONE) "" else "f${frequency.name}_"
            val weekSegment = if (
                frequency == FlexiblePaymentFrequency.WEEKLY &&
                weekStartDayOfWeek != null &&
                weekStartDayOfWeek in Calendar.SUNDAY..Calendar.SATURDAY
            ) {
                "w${weekStartDayOfWeek}_"
            } else {
                ""
            }
            return "${FLEX_MIN_GROUP_PREFIX}${formattedMin}_${freqSegment}${weekSegment}$cleanUnique".take(128)
        }

        fun updateFlexibleMinimumGroupId(
            currentGroupId: String,
            newMinAmount: Double,
            newFrequency: FlexiblePaymentFrequency? = null,
            newWeekStartDayOfWeek: Int? = null
        ): String {
            if (!currentGroupId.startsWith(FLEX_MIN_GROUP_PREFIX, ignoreCase = true)) return currentGroupId
            val trimmed = currentGroupId.trim()
            val match = FLEX_MIN_FULL_PREFIX_REGEX.find(trimmed)
            val resolvedMin = if (newMinAmount > 0.0) {
                newMinAmount
            } else {
                decodeFlexibleMinimumAmount(trimmed).coerceAtLeast(1.0)
            }
            val resolvedFrequency = newFrequency ?: decodeFlexiblePaymentFrequency(trimmed)
            val existingEncodedWeek = match?.groupValues?.getOrNull(3)?.toIntOrNull()
            val resolvedWeekStart = newWeekStartDayOfWeek ?: existingEncodedWeek
            val uniqueSuffix = if (match != null && match.range.last + 1 < trimmed.length) {
                trimmed.substring(match.range.last + 1).ifBlank { "plan" }
            } else {
                "plan"
            }
            return encodeFlexibleMinimumGroupId(
                minAmount = resolvedMin.coerceAtLeast(1.0),
                uniqueId = uniqueSuffix,
                frequency = resolvedFrequency,
                weekStartDayOfWeek = resolvedWeekStart
            )
        }

        fun decodeFlexibleMinimumAmount(rawGroupId: String): Double {
            if (!rawGroupId.startsWith(FLEX_MIN_GROUP_PREFIX, ignoreCase = true)) return 0.0
            val match = FLEX_MIN_REGEX.find(rawGroupId.trim()) ?: return 0.0
            return (match.groupValues.getOrNull(1)?.toDoubleOrNull() ?: 0.0).coerceAtLeast(0.0)
        }

        fun decodeFlexiblePaymentFrequency(
            rawGroupId: String,
            fallbackPlanFrequency: String = ""
        ): FlexiblePaymentFrequency {
            if (!rawGroupId.startsWith(FLEX_MIN_GROUP_PREFIX, ignoreCase = true)) {
                return FlexiblePaymentFrequency.NONE
            }
            val match = FLEX_MIN_FULL_PREFIX_REGEX.find(rawGroupId.trim())
            val encodedFreq = match?.groupValues?.getOrNull(2).orEmpty()
            if (encodedFreq.isNotBlank()) {
                return FlexiblePaymentFrequency.fromNameOrNull(encodedFreq) ?: FlexiblePaymentFrequency.NONE
            }
            return when (fallbackPlanFrequency.trim().uppercase(Locale.ROOT)) {
                PaymentPlanFrequency.WEEKLY.name -> FlexiblePaymentFrequency.WEEKLY
                PaymentPlanFrequency.BIWEEKLY.name -> FlexiblePaymentFrequency.BIWEEKLY
                PaymentPlanFrequency.MONTHLY.name -> FlexiblePaymentFrequency.MONTHLY
                else -> FlexiblePaymentFrequency.NONE
            }
        }

        fun decodeFlexibleWeekStartDayOfWeek(
            rawGroupId: String,
            planName: String = "",
            displayLabel: String = ""
        ): Int {
            if (rawGroupId.startsWith(FLEX_MIN_GROUP_PREFIX, ignoreCase = true)) {
                val match = FLEX_MIN_FULL_PREFIX_REGEX.find(rawGroupId.trim())
                val encodedDow = match?.groupValues?.getOrNull(3)?.toIntOrNull()
                if (encodedDow != null && encodedDow in Calendar.SUNDAY..Calendar.SATURDAY) {
                    return encodedDow
                }
            }
            return if (isCadenaDeOroPlanName(planName, displayLabel)) {
                Calendar.SATURDAY
            } else {
                Calendar.MONDAY
            }
        }

        fun startOfCustomWeekMillis(
            dateMillis: Long,
            weekStartDayOfWeek: Int = Calendar.MONDAY
        ): Long {
            val normalizedStart = startOfDayMillis(dateMillis)
            val cal = Calendar.getInstance().apply { timeInMillis = normalizedStart }
            val currentDow = cal.get(Calendar.DAY_OF_WEEK)
            val targetDow = if (weekStartDayOfWeek in Calendar.SUNDAY..Calendar.SATURDAY) {
                weekStartDayOfWeek
            } else {
                Calendar.MONDAY
            }
            val diffDays = (currentDow - targetDow + 7) % 7
            if (diffDays > 0) {
                cal.add(Calendar.DAY_OF_YEAR, -diffDays)
            }
            return startOfDayMillis(cal.timeInMillis)
        }

        fun isDateInCurrentFlexiblePeriod(
            dateMillis: Long,
            frequency: FlexiblePaymentFrequency,
            referenceMillis: Long = System.currentTimeMillis(),
            weekStartDayOfWeek: Int = Calendar.MONDAY
        ): Boolean {
            if (dateMillis <= 0L || frequency == FlexiblePaymentFrequency.NONE) return false
            val normalizedTarget = normalizeCalendarDateMillis(dateMillis)
            val normalizedRef = normalizeCalendarDateMillis(referenceMillis)
            return when (frequency) {
                FlexiblePaymentFrequency.NONE -> false
                FlexiblePaymentFrequency.DAILY -> {
                    startOfDayMillis(normalizedTarget) == startOfDayMillis(normalizedRef)
                }
                FlexiblePaymentFrequency.WEEKLY -> {
                    startOfCustomWeekMillis(normalizedTarget, weekStartDayOfWeek) ==
                        startOfCustomWeekMillis(normalizedRef, weekStartDayOfWeek)
                }
                FlexiblePaymentFrequency.BIWEEKLY -> {
                    val targetCal = Calendar.getInstance().apply { timeInMillis = normalizedTarget }
                    val refCal = Calendar.getInstance().apply { timeInMillis = normalizedRef }
                    val sameMonth = targetCal.get(Calendar.YEAR) == refCal.get(Calendar.YEAR) &&
                        targetCal.get(Calendar.MONTH) == refCal.get(Calendar.MONTH)
                    if (!sameMonth) {
                        false
                    } else {
                        val targetFirstHalf = targetCal.get(Calendar.DAY_OF_MONTH) <= 15
                        val refFirstHalf = refCal.get(Calendar.DAY_OF_MONTH) <= 15
                        targetFirstHalf == refFirstHalf
                    }
                }
                FlexiblePaymentFrequency.MONTHLY -> {
                    val targetCal = Calendar.getInstance().apply { timeInMillis = normalizedTarget }
                    val refCal = Calendar.getInstance().apply { timeInMillis = normalizedRef }
                    targetCal.get(Calendar.YEAR) == refCal.get(Calendar.YEAR) &&
                        targetCal.get(Calendar.MONTH) == refCal.get(Calendar.MONTH)
                }
            }
        }

        private const val ONE_DAY_UTC_MILLIS = 86_400_000L
        private val UTC_CAL_TL = object : ThreadLocal<Calendar>() {
            override fun initialValue(): Calendar = Calendar.getInstance(TimeZone.getTimeZone("UTC"))
        }
        private val LOCAL_CAL_TL = object : ThreadLocal<Calendar>() {
            override fun initialValue(): Calendar = Calendar.getInstance()
        }

        fun formatInstallmentLabel(planName: String, installmentIndex: Int, totalInstallments: Int): String {
            val clean = planName.trim().ifBlank { "Plan" }
            return "$clean [ $installmentIndex / $totalInstallments ]"
        }

        fun normalizeCalendarDateMillis(millis: Long): Long {
            if (millis <= 0L) return System.currentTimeMillis()
            if (millis % ONE_DAY_UTC_MILLIS == 0L) {
                val utcCal = UTC_CAL_TL.get()!!.apply {
                    timeInMillis = millis
                }
                val localCal = LOCAL_CAL_TL.get()!!.apply {
                    set(Calendar.YEAR, utcCal.get(Calendar.YEAR))
                    set(Calendar.MONTH, utcCal.get(Calendar.MONTH))
                    set(Calendar.DAY_OF_MONTH, utcCal.get(Calendar.DAY_OF_MONTH))
                    set(Calendar.HOUR_OF_DAY, 12)
                    set(Calendar.MINUTE, 0)
                    set(Calendar.SECOND, 0)
                    set(Calendar.MILLISECOND, 0)
                }
                return localCal.timeInMillis
            }
            return millis
        }

        fun utcPickerMillisToLocalNoonMillis(utcMillis: Long): Long {
            val utcCal = UTC_CAL_TL.get()!!.apply {
                timeInMillis = utcMillis
            }
            return LOCAL_CAL_TL.get()!!.apply {
                set(Calendar.YEAR, utcCal.get(Calendar.YEAR))
                set(Calendar.MONTH, utcCal.get(Calendar.MONTH))
                set(Calendar.DAY_OF_MONTH, utcCal.get(Calendar.DAY_OF_MONTH))
                set(Calendar.HOUR_OF_DAY, 12)
                set(Calendar.MINUTE, 0)
                set(Calendar.SECOND, 0)
                set(Calendar.MILLISECOND, 0)
            }.timeInMillis
        }

        fun localMillisToUtcPickerMillis(localMillis: Long): Long {
            val normalized = normalizeCalendarDateMillis(localMillis)
            val localCal = LOCAL_CAL_TL.get()!!.apply {
                timeInMillis = normalized
            }
            return UTC_CAL_TL.get()!!.apply {
                clear()
                set(
                    localCal.get(Calendar.YEAR),
                    localCal.get(Calendar.MONTH),
                    localCal.get(Calendar.DAY_OF_MONTH),
                    0,
                    0,
                    0
                )
                set(Calendar.MILLISECOND, 0)
            }.timeInMillis
        }

        fun startOfDayMillis(millis: Long): Long {
            val normalized = normalizeCalendarDateMillis(millis)
            val cal = LOCAL_CAL_TL.get()!!.apply {
                timeInMillis = normalized
                set(Calendar.HOUR_OF_DAY, 0)
                set(Calendar.MINUTE, 0)
                set(Calendar.SECOND, 0)
                set(Calendar.MILLISECOND, 0)
            }
            return cal.timeInMillis
        }

        fun isSameCalendarDay(millisA: Long, millisB: Long): Boolean {
            if (millisA <= 0L || millisB <= 0L) return false
            return startOfDayMillis(millisA) == startOfDayMillis(millisB)
        }

        /**
         * Shifts a calendar timestamp by [days] calendar days while preserving local noon
         * across Daylight Saving Time transitions.
         */
        fun shiftCalendarDays(millis: Long, days: Int): Long {
            val normalized = normalizeCalendarDateMillis(millis)
            if (days == 0) return normalized
            val cal = Calendar.getInstance().apply {
                timeInMillis = normalized
                add(Calendar.DAY_OF_YEAR, days)
                set(Calendar.HOUR_OF_DAY, 12)
                set(Calendar.MINUTE, 0)
                set(Calendar.SECOND, 0)
                set(Calendar.MILLISECOND, 0)
            }
            return cal.timeInMillis
        }

        /**
         * Rounds any positive contribution amount to the nearest multiple of 10 to simplify cash distribution.
         * For example: $143 -> $140, $146 -> $150, $4 -> $10.
         */
        fun roundToNearestTen(amount: Double): Double {
            if (amount <= 0.0) return 0.0
            val rounded = round(amount / 10.0) * 10.0
            return if (rounded < 10.0) 10.0 else rounded
        }

        /**
         * Formats [millis] into a local calendar date key ("yyyy-MM-dd") safely without SimpleDateFormat contention.
         */
        fun dateKeyForMillis(millis: Long): String {
            val cal = Calendar.getInstance().apply { timeInMillis = millis }
            val year = cal.get(Calendar.YEAR)
            val month = cal.get(Calendar.MONTH) + 1
            val day = cal.get(Calendar.DAY_OF_MONTH)
            return String.format(Locale.US, "%04d-%02d-%02d", year, month, day)
        }

        /**
         * Parses a "yyyy-MM-dd" date key into local 12:00:00 noon epoch milliseconds.
         */
        fun parseDateKeyToLocalNoonMillis(dateKey: String): Long? {
            val parts = dateKey.trim().split("-")
            if (parts.size != 3) return null
            val year = parts[0].toIntOrNull() ?: return null
            val month = parts[1].toIntOrNull() ?: return null
            val day = parts[2].toIntOrNull() ?: return null
            if (year !in 2000..2100 || month !in 1..12 || day !in 1..31) return null
            return Calendar.getInstance().apply {
                clear()
                set(Calendar.YEAR, year)
                set(Calendar.MONTH, month - 1)
                set(Calendar.DAY_OF_MONTH, day)
                set(Calendar.HOUR_OF_DAY, 12)
                set(Calendar.MINUTE, 0)
                set(Calendar.SECOND, 0)
                set(Calendar.MILLISECOND, 0)
            }.timeInMillis
        }

        /**
         * Returns true if [millis] falls on Sunday or on a date key explicitly marked as non-working.
         */
        fun isNonWorkingDay(millis: Long, nonWorkingDateKeys: Set<String>): Boolean {
            val cal = Calendar.getInstance().apply { timeInMillis = millis }
            if (cal.get(Calendar.DAY_OF_WEEK) == Calendar.SUNDAY) return true
            if (nonWorkingDateKeys.isEmpty()) return false
            val key = String.format(
                Locale.US,
                "%04d-%02d-%02d",
                cal.get(Calendar.YEAR),
                cal.get(Calendar.MONTH) + 1,
                cal.get(Calendar.DAY_OF_MONTH)
            )
            return key in nonWorkingDateKeys
        }

        /**
         * Counts the exact number of working days (Monday through Saturday, excluding Sundays and
         * any user-selected [nonWorkingDateKeys]) between [fromMillis] and [toMillis] inclusive.
         * May return 0 if every day in the range is Sunday or marked non-working.
         */
        fun countRawWorkingDaysMonToSat(
            fromMillis: Long,
            toMillis: Long,
            nonWorkingDateKeys: Set<String> = emptySet()
        ): Int {
            val startDay = startOfDayMillis(fromMillis)
            val endDay = startOfDayMillis(toMillis)
            if (endDay < startDay) return 0

            val cal = Calendar.getInstance().apply { timeInMillis = startDay }
            var count = 0
            while (cal.timeInMillis <= endDay) {
                val dow = cal.get(Calendar.DAY_OF_WEEK)
                if (dow != Calendar.SUNDAY) {
                    val isCustomOff = nonWorkingDateKeys.isNotEmpty() && String.format(
                        Locale.US,
                        "%04d-%02d-%02d",
                        cal.get(Calendar.YEAR),
                        cal.get(Calendar.MONTH) + 1,
                        cal.get(Calendar.DAY_OF_MONTH)
                    ) in nonWorkingDateKeys
                    if (!isCustomOff) {
                        count++
                    }
                }
                cal.add(Calendar.DAY_OF_YEAR, 1)
            }
            return count
        }

        /**
         * Counts how many user-selected [nonWorkingDateKeys] (Mon-Sat) fall inside [fromMillis]..[toMillis] inclusive.
         */
        fun countCustomNonWorkingDaysInRange(
            fromMillis: Long,
            toMillis: Long,
            nonWorkingDateKeys: Set<String>
        ): Int {
            if (nonWorkingDateKeys.isEmpty()) return 0
            val startDay = startOfDayMillis(fromMillis)
            val endDay = startOfDayMillis(toMillis)
            if (endDay < startDay) return 0

            val cal = Calendar.getInstance().apply { timeInMillis = startDay }
            var count = 0
            while (cal.timeInMillis <= endDay) {
                val dow = cal.get(Calendar.DAY_OF_WEEK)
                if (dow != Calendar.SUNDAY) {
                    val key = String.format(
                        Locale.US,
                        "%04d-%02d-%02d",
                        cal.get(Calendar.YEAR),
                        cal.get(Calendar.MONTH) + 1,
                        cal.get(Calendar.DAY_OF_MONTH)
                    )
                    if (key in nonWorkingDateKeys) {
                        count++
                    }
                }
                cal.add(Calendar.DAY_OF_YEAR, 1)
            }
            return count
        }

        /**
         * Counts the number of business days (Monday through Saturday, excluding Sunday and
         * any user-selected [nonWorkingDateKeys]) between [fromMillis] and [toMillis] inclusive,
         * guaranteed to be at least 1 for safe daily division.
         */
        fun countBusinessDaysMonToSat(
            fromMillis: Long,
            toMillis: Long,
            nonWorkingDateKeys: Set<String> = emptySet()
        ): Int {
            val startDay = startOfDayMillis(fromMillis)
            val endDay = startOfDayMillis(toMillis)
            if (endDay < startDay) return 1
            return countRawWorkingDaysMonToSat(
                fromMillis = startDay,
                toMillis = endDay,
                nonWorkingDateKeys = nonWorkingDateKeys
            ).coerceAtLeast(1)
        }

        fun advanceDateByFrequency(
            baseMillis: Long,
            frequency: PaymentPlanFrequency,
            steps: Int
        ): Long {
            val normalizedBase = normalizeCalendarDateMillis(baseMillis)
            if (steps <= 0 || frequency == PaymentPlanFrequency.NONE) return normalizedBase
            val cal = Calendar.getInstance().apply { timeInMillis = normalizedBase }
            when (frequency) {
                PaymentPlanFrequency.WEEKLY -> cal.add(Calendar.DAY_OF_YEAR, 7 * steps)
                PaymentPlanFrequency.BIWEEKLY -> cal.add(Calendar.DAY_OF_YEAR, 14 * steps)
                PaymentPlanFrequency.MONTHLY -> cal.add(Calendar.MONTH, steps)
                PaymentPlanFrequency.NONE -> {}
            }
            return cal.timeInMillis
        }

        /**
         * Builds the Monday-through-Saturday traffic-light progress indicators for the active week of [plan].
         * Shows days from Monday of the due/active week up to the due day of that week (Mon..Sat),
         * marking days before [effectivePlanStart] or after [todayStart] as [TrafficLightStatus.INACTIVE],
         * today (if unpaid) as [TrafficLightStatus.TODAY_PENDING], past unpaid days in cycle as [TrafficLightStatus.RED],
         * and days with contributions as [TrafficLightStatus.GREEN].
         */
        fun buildWeekTrafficLightIndicators(
            plan: PaymentPlan,
            contributions: List<PaymentContribution>,
            todayMillis: Long = System.currentTimeMillis(),
            effectiveStartOverrideMillis: Long? = null,
            nonWorkingDateKeys: Set<String> = emptySet()
        ): List<DayTrafficLightIndicator> {
            val todayStart = startOfDayMillis(todayMillis)
            val dueStart = startOfDayMillis(plan.dueDateMillis)
            val rawPlanStart = startOfDayMillis(effectiveStartOverrideMillis ?: plan.startDateMillis)
            val effectivePlanStart = minOf(rawPlanStart, dueStart)

            val anchorMillis = when {
                todayStart > dueStart -> dueStart
                todayStart < effectivePlanStart -> dueStart
                else -> todayStart
            }

            val mondayCal = Calendar.getInstance().apply {
                firstDayOfWeek = Calendar.MONDAY
                timeInMillis = anchorMillis
                set(Calendar.HOUR_OF_DAY, 0)
                set(Calendar.MINUTE, 0)
                set(Calendar.SECOND, 0)
                set(Calendar.MILLISECOND, 0)
                val dow = get(Calendar.DAY_OF_WEEK)
                val diffToMonday = if (dow == Calendar.SUNDAY) -6 else (Calendar.MONDAY - dow)
                add(Calendar.DAY_OF_YEAR, diffToMonday)
            }

            val saturdayOfAnchorWeek = (mondayCal.clone() as Calendar).apply {
                add(Calendar.DAY_OF_YEAR, 5)
            }.timeInMillis

            val lastDayOfRow = minOf(saturdayOfAnchorWeek, dueStart).coerceAtLeast(mondayCal.timeInMillis)

            val daySpecs = listOf(
                Calendar.MONDAY to "Lun",
                Calendar.TUESDAY to "Mar",
                Calendar.WEDNESDAY to "Mié",
                Calendar.THURSDAY to "Jue",
                Calendar.FRIDAY to "Vie",
                Calendar.SATURDAY to "Sáb"
            )

            val indicators = mutableListOf<DayTrafficLightIndicator>()
            val iterCal = mondayCal.clone() as Calendar

            for ((dowConst, shortName) in daySpecs) {
                val dayStartMillis = iterCal.timeInMillis
                if (dayStartMillis <= lastDayOfRow) {
                    val dayContribs = contributions.filter { isSameCalendarDay(it.dateMillis, dayStartMillis) }
                    val daySum = dayContribs.sumOf { it.amount }
                    val isCompletedPlan = (plan.totalAmount - plan.paidAmount) <= 0.009 &&
                        dayStartMillis in effectivePlanStart..todayStart
                    val isTodayFlag = isSameCalendarDay(dayStartMillis, todayStart)
                    val isMarkedNonWorking = nonWorkingDateKeys.isNotEmpty() &&
                        dateKeyForMillis(dayStartMillis) in nonWorkingDateKeys

                    val lightStatus = when {
                        daySum > 0.0 || isCompletedPlan -> TrafficLightStatus.GREEN
                        isMarkedNonWorking -> TrafficLightStatus.NON_WORKING
                        else -> TrafficLightStatus.RED
                    }

                    indicators.add(
                        DayTrafficLightIndicator(
                            dayOfWeekCalendar = dowConst,
                            shortLabel = shortName,
                            dateMillis = dayStartMillis,
                            status = lightStatus,
                            contributedAmount = daySum,
                            isToday = isTodayFlag
                        )
                    )
                }
                iterCal.add(Calendar.DAY_OF_YEAR, 1)
            }

            return indicators
        }

        fun isDirectPayPlanName(rawName: String): Boolean {
            val normalized = rawName.lowercase(Locale.ROOT)
                .replace("á", "a")
                .replace("é", "e")
                .replace("í", "i")
                .replace("ó", "o")
                .replace("ú", "u")
            return normalized.contains("nomina")
        }

        const val AUTO_PAYROLL_ID_PREFIX = "auto_nomina_"

        fun autoPayrollPlanId(year: Long, weekOfYear: Long): String {
            return "${AUTO_PAYROLL_ID_PREFIX}${year}_${weekOfYear}"
        }

        fun isAutoPayrollPlanId(planId: String): Boolean {
            return planId.startsWith(AUTO_PAYROLL_ID_PREFIX)
        }

        fun parseAutoPayrollYearAndWeek(planId: String): Pair<Long, Long>? {
            if (!isAutoPayrollPlanId(planId)) return null
            val parts = planId.removePrefix(AUTO_PAYROLL_ID_PREFIX).split("_")
            if (parts.size != 2) return null
            val y = parts[0].toLongOrNull() ?: return null
            val w = parts[1].toLongOrNull() ?: return null
            return if (y in 2001L..2100L && w in 1L..53L) (y to w) else null
        }

        fun computeWeekMondayToSaturdayNoonMillis(year: Long, weekOfYear: Long): Pair<Long, Long> {
            val cal = Calendar.getInstance(Locale.US).apply {
                clear()
                firstDayOfWeek = Calendar.MONDAY
                minimalDaysInFirstWeek = 4
                setWeekDate(year.toInt(), weekOfYear.toInt().coerceIn(1, 53), Calendar.MONDAY)
                set(Calendar.HOUR_OF_DAY, 12)
                set(Calendar.MINUTE, 0)
                set(Calendar.SECOND, 0)
                set(Calendar.MILLISECOND, 0)
            }
            val monNoon = cal.timeInMillis
            val satNoon = (cal.clone() as Calendar).apply {
                add(Calendar.DAY_OF_YEAR, 5)
            }.timeInMillis
            return monNoon to satNoon
        }

        fun isYearTurnTransitionPeriod(
            referenceMillis: Long = System.currentTimeMillis()
        ): Boolean {
            val (_, currentWeek) = LedgerTransaction.computeYearAndWeek(referenceMillis)
            return currentWeek >= 50L || currentWeek <= 3L
        }

        fun shouldDisplayYearForWeek(
            year: Long,
            weekOfYear: Long,
            referenceMillis: Long = System.currentTimeMillis()
        ): Boolean {
            val (currentYear, currentWeek) = LedgerTransaction.computeYearAndWeek(referenceMillis)
            if (year < currentYear - 1L) return true
            val inTransitionNow = currentWeek >= 50L || currentWeek <= 3L
            if (!inTransitionNow) return false
            val isEdgeWeek = weekOfYear >= 50L || weekOfYear <= 3L
            return isEdgeWeek && kotlin.math.abs(year - currentYear) <= 1L
        }

        fun formatWeekNumberPadded(weekOfYear: Long): String {
            return weekOfYear.coerceIn(1L, 53L).toString().padStart(2, '0')
        }

        fun formatPayrollWeekTitle(
            year: Long,
            weekOfYear: Long,
            referenceMillis: Long = System.currentTimeMillis()
        ): String {
            val wStr = formatWeekNumberPadded(weekOfYear)
            return if (shouldDisplayYearForWeek(year, weekOfYear, referenceMillis)) {
                "Semana $wStr ($year)"
            } else {
                "Semana $wStr"
            }
        }

        fun formatAutoPayrollPlanName(
            year: Long,
            weekOfYear: Long,
            referenceMillis: Long = System.currentTimeMillis()
        ): String {
            val wStr = formatWeekNumberPadded(weekOfYear)
            return if (shouldDisplayYearForWeek(year, weekOfYear, referenceMillis)) {
                "Nómina semana $wStr ($year)"
            } else {
                "Nómina semana $wStr"
            }
        }

        fun resolveDynamicPayrollDisplayLabel(
            plan: PaymentPlan,
            referenceMillis: Long = System.currentTimeMillis()
        ): String {
            val parsed = parseAutoPayrollYearAndWeek(plan.id)
            if (parsed != null) {
                return formatAutoPayrollPlanName(parsed.first, parsed.second, referenceMillis)
            }
            return plan.displayLabel.ifBlank { plan.name }
        }
    }

    fun defaultContributionStatus(): ContributionStatus {
        return if (isDirectPayPlanName("$name $displayLabel")) {
            ContributionStatus.PAGADO
        } else {
            ContributionStatus.EN_CAJA
        }
    }
}

enum class ContributionStatus(val label: String) {
    EN_CAJA("En caja"),
    PAGADO("Pagado")
}

@Keep
@Immutable
@IgnoreExtraProperties
data class PaymentPlanReceipt(
    @DocumentId val id: String = "",
    val userId: String = "",
    val planId: String = "",
    val imageBase64: String = "",
    val mimeType: String = "image/jpeg",
    val width: Long = 0L,
    val height: Long = 0L,
    val sizeBytes: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun toCreateMap(authenticatedUserId: String): Map<String, Any> = mapOf(
        "userId" to authenticatedUserId,
        "planId" to planId.trim().take(128),
        "imageBase64" to imageBase64.take(MAX_BASE64_LENGTH),
        "mimeType" to sanitizeMimeType(mimeType),
        "width" to width.coerceIn(1L, 8000L),
        "height" to height.coerceIn(1L, 8000L),
        "sizeBytes" to sizeBytes.coerceIn(1L, MAX_BINARY_BYTES),
        "createdAt" to FieldValue.serverTimestamp(),
        "updatedAt" to FieldValue.serverTimestamp()
    )

    fun toUpdateMap(): Map<String, Any> = mapOf(
        "imageBase64" to imageBase64.take(MAX_BASE64_LENGTH),
        "mimeType" to sanitizeMimeType(mimeType),
        "width" to width.coerceIn(1L, 8000L),
        "height" to height.coerceIn(1L, 8000L),
        "sizeBytes" to sizeBytes.coerceIn(1L, MAX_BINARY_BYTES),
        "updatedAt" to FieldValue.serverTimestamp()
    )

    companion object {
        const val MAX_BASE64_LENGTH = 900_000
        const val MAX_BINARY_BYTES = 700_000L

        fun sanitizeMimeType(raw: String): String = when (raw.lowercase(Locale.US)) {
            "image/webp" -> "image/webp"
            "image/png" -> "image/png"
            else -> "image/jpeg"
        }
    }
}

@Immutable
@IgnoreExtraProperties
data class PaymentContribution(
    @DocumentId val id: String = "",
    val userId: String = "",
    val planId: String = "",
    val amount: Double = 0.0,
    val dateMillis: Long = 0L,
    val note: String = "",
    val accountId: String = DEFAULT_CASH_ACCOUNT_ID,
    val accountName: String = DEFAULT_CASH_ACCOUNT_NAME,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    enum class PayrollMovementType(val code: String, val label: String) {
        ABONO("A", "Abono"),
        ADELANTO("D", "Adelanto"),
        LIQUIDACION("L", "Liquidación");

        companion object {
            fun fromCode(raw: String): PayrollMovementType? =
                entries.firstOrNull { it.code.equals(raw.trim(), ignoreCase = true) }
        }
    }

    val isFromWhatsApp: Boolean
        get() = note.contains("[WhatsApp]", ignoreCase = true) ||
            note.contains("WhatsApp", ignoreCase = true) ||
            note.contains("[WA]", ignoreCase = true) ||
            note.contains("registrado por mensaje", ignoreCase = true)

    val payrollEmployeeId: String
        get() = PAYROLL_EMP_REGEX.find(note)?.groupValues?.getOrNull(1)?.trim().orEmpty()

    val payrollMovementType: PayrollMovementType?
        get() = PAYROLL_TYPE_REGEX.find(note)?.groupValues?.getOrNull(1)?.let {
            PayrollMovementType.fromCode(it)
        }

    val contributionStatus: ContributionStatus
        get() = when {
            accountId.equals(DIRECT_PAID_ACCOUNT_ID, ignoreCase = true) ||
                accountName.equals(DIRECT_PAID_ACCOUNT_NAME, ignoreCase = true) ||
                note.contains(PAGADO_NOTE_MARKER, ignoreCase = true) -> ContributionStatus.PAGADO
            else -> ContributionStatus.EN_CAJA
        }

    fun resolveStatusForPlan(plan: PaymentPlan?): ContributionStatus {
        return when {
            accountId.equals(DIRECT_PAID_ACCOUNT_ID, ignoreCase = true) ||
                accountName.equals(DIRECT_PAID_ACCOUNT_NAME, ignoreCase = true) ||
                note.contains(PAGADO_NOTE_MARKER, ignoreCase = true) -> ContributionStatus.PAGADO
            note.contains(EN_CAJA_NOTE_MARKER, ignoreCase = true) -> ContributionStatus.EN_CAJA
            plan != null && plan.defaultContributionStatus() == ContributionStatus.PAGADO -> ContributionStatus.PAGADO
            else -> ContributionStatus.EN_CAJA
        }
    }

    fun withContributionStatus(
        status: ContributionStatus,
        targetAccountId: String? = null,
        targetAccountName: String? = null
    ): PaymentContribution {
        val empId = payrollEmployeeId.takeIf { it.isNotBlank() }
        val movType = payrollMovementType
        val cleanNoteText = cleanStatusMarkers(note)
        return when (status) {
            ContributionStatus.PAGADO -> {
                val baseNote = cleanNoteText.ifBlank { "Aporte pagado" }
                copy(
                    note = buildPayrollNote(
                        humanNote = baseNote,
                        status = ContributionStatus.PAGADO,
                        employeeId = empId,
                        movementType = movType
                    ),
                    accountId = DIRECT_PAID_ACCOUNT_ID,
                    accountName = DIRECT_PAID_ACCOUNT_NAME
                )
            }
            ContributionStatus.EN_CAJA -> {
                val baseNote = cleanNoteText.ifBlank { "Aporte en caja" }
                val resolvedAccountId = when {
                    !targetAccountId.isNullOrBlank() && !targetAccountId.equals(DIRECT_PAID_ACCOUNT_ID, ignoreCase = true) ->
                        targetAccountId.trim()
                    accountId.equals(DIRECT_PAID_ACCOUNT_ID, ignoreCase = true) || accountId.isBlank() ->
                        DEFAULT_CASH_ACCOUNT_ID
                    else -> accountId
                }
                val resolvedAccountName = when {
                    !targetAccountName.isNullOrBlank() && !targetAccountName.equals(DIRECT_PAID_ACCOUNT_NAME, ignoreCase = true) ->
                        targetAccountName.trim()
                    accountName.equals(DIRECT_PAID_ACCOUNT_NAME, ignoreCase = true) || accountName.isBlank() ->
                        DEFAULT_CASH_ACCOUNT_NAME
                    else -> accountName
                }
                copy(
                    note = buildPayrollNote(
                        humanNote = baseNote,
                        status = ContributionStatus.EN_CAJA,
                        employeeId = empId,
                        movementType = movType
                    ),
                    accountId = resolvedAccountId,
                    accountName = resolvedAccountName
                )
            }
        }
    }

    fun toCreateMap(authenticatedUserId: String): Map<String, Any> = mapOf(
        "userId" to authenticatedUserId,
        "planId" to planId.trim().take(128),
        "amount" to amount.coerceAtLeast(0.01),
        "dateMillis" to dateMillis.coerceAtLeast(0L),
        "note" to note.trim().take(200),
        "accountId" to accountId.trim().ifBlank { DEFAULT_CASH_ACCOUNT_ID }.take(128),
        "accountName" to accountName.trim().ifBlank { DEFAULT_CASH_ACCOUNT_NAME }.take(100),
        "createdAt" to FieldValue.serverTimestamp(),
        "updatedAt" to FieldValue.serverTimestamp()
    )

    companion object {
        const val DEFAULT_CASH_ACCOUNT_ID = "acc_efectivo"
        const val DEFAULT_CASH_ACCOUNT_NAME = "Efectivo"
        const val DIRECT_PAID_ACCOUNT_ID = "paid_direct"
        const val DIRECT_PAID_ACCOUNT_NAME = "Pagado"
        const val PAGADO_NOTE_MARKER = "[PAGADO]"
        const val EN_CAJA_NOTE_MARKER = "[EN_CAJA]"

        private val STATUS_MARKER_REGEX = Regex("\\[(?:PAGADO|EN_CAJA)\\]\\s*", RegexOption.IGNORE_CASE)
        private val PAYROLL_EMP_REGEX = Regex("\\[E:([^\\]]+)\\]\\s*", RegexOption.IGNORE_CASE)
        private val PAYROLL_TYPE_REGEX = Regex("\\[T:([^\\]]+)\\]\\s*", RegexOption.IGNORE_CASE)
        private val PAYROLL_META_REGEX = Regex("\\[(?:E|T):[^\\]]+\\]\\s*", RegexOption.IGNORE_CASE)

        fun cleanStatusMarkers(rawNote: String): String {
            if (rawNote.isBlank()) return ""
            val withoutStatus = STATUS_MARKER_REGEX.replace(rawNote, "")
            return PAYROLL_META_REGEX.replace(withoutStatus, "").trim()
        }

        fun buildPayrollNote(
            humanNote: String,
            status: ContributionStatus,
            employeeId: String? = null,
            movementType: PayrollMovementType? = null
        ): String {
            val statusMarker = if (status == ContributionStatus.PAGADO) {
                PAGADO_NOTE_MARKER
            } else {
                EN_CAJA_NOTE_MARKER
            }
            val metaPrefix = buildString {
                val cleanEmp = employeeId?.replace("[", "")?.replace("]", "")?.trim().orEmpty()
                if (cleanEmp.isNotEmpty()) append("[E:${cleanEmp.take(64)}]")
                if (movementType != null) append("[T:${movementType.code}]")
            }
            val cleanHuman = cleanStatusMarkers(humanNote).ifBlank {
                when (movementType) {
                    PayrollMovementType.ADELANTO -> "Adelanto de nómina"
                    PayrollMovementType.LIQUIDACION -> "Liquidación de nómina"
                    PayrollMovementType.ABONO -> "Pago de nómina"
                    null -> if (status == ContributionStatus.PAGADO) "Aporte pagado" else "Aporte en caja"
                }
            }
            val fullPrefix = if (metaPrefix.isNotEmpty()) {
                "$statusMarker $metaPrefix "
            } else {
                "$statusMarker "
            }
            val maxHumanLen = (200 - fullPrefix.length).coerceAtLeast(20)
            return (fullPrefix + cleanHuman.take(maxHumanLen)).trim().take(200)
        }
    }
}

@Immutable
@IgnoreExtraProperties
data class FinancialAccount(
    @DocumentId val id: String = "",
    val userId: String = "",
    val name: String = "",
    val accountType: String = FinancialAccountType.CASH.name,
    val initialBalance: Double = 0.0,
    val colorKey: String = "emerald",
    val isDefault: Boolean = false,
    val isPreset: Boolean = isDefault,
    val sortOrder: Long = 10L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun toCreateMap(authenticatedUserId: String): Map<String, Any> = mapOf(
        "userId" to authenticatedUserId,
        "name" to name.trim().take(80),
        "accountType" to accountType,
        "initialBalance" to initialBalance.coerceIn(-100_000_000.0, 100_000_000.0),
        "colorKey" to colorKey.trim().ifBlank { "emerald" }.take(30),
        "isDefault" to (isDefault || isPreset),
        "createdAt" to FieldValue.serverTimestamp(),
        "updatedAt" to FieldValue.serverTimestamp()
    )

    fun toUpdateMap(): Map<String, Any> = mapOf(
        "name" to name.trim().take(80),
        "accountType" to accountType,
        "initialBalance" to initialBalance.coerceIn(-100_000_000.0, 100_000_000.0),
        "colorKey" to colorKey.trim().ifBlank { "emerald" }.take(30),
        "isDefault" to (isDefault || isPreset),
        "updatedAt" to FieldValue.serverTimestamp()
    )

    companion object {
        fun defaultPresetAccounts(userId: String): List<FinancialAccount> = listOf(
            FinancialAccount(
                id = "acc_efectivo",
                userId = userId,
                name = "Efectivo",
                accountType = FinancialAccountType.CASH.name,
                initialBalance = 0.0,
                colorKey = "emerald",
                isDefault = true,
                isPreset = true,
                sortOrder = 0L
            ),
            FinancialAccount(
                id = "acc_cartera",
                userId = userId,
                name = "Cartera",
                accountType = FinancialAccountType.WALLET.name,
                initialBalance = 0.0,
                colorKey = "amber",
                isDefault = true,
                isPreset = true,
                sortOrder = 1L
            ),
            FinancialAccount(
                id = "acc_caja_chica",
                userId = userId,
                name = "Caja Chica",
                accountType = FinancialAccountType.PETTY_CASH.name,
                initialBalance = 0.0,
                colorKey = "teal",
                isDefault = true,
                isPreset = true,
                sortOrder = 2L
            ),
            FinancialAccount(
                id = "acc_bbva",
                userId = userId,
                name = "BBVA",
                accountType = FinancialAccountType.BANK.name,
                initialBalance = 0.0,
                colorKey = "blue",
                isDefault = true,
                isPreset = true,
                sortOrder = 3L
            ),
            FinancialAccount(
                id = "acc_nu",
                userId = userId,
                name = "Nu",
                accountType = FinancialAccountType.DIGITAL.name,
                initialBalance = 0.0,
                colorKey = "purple",
                isDefault = true,
                isPreset = true,
                sortOrder = 4L
            ),
            FinancialAccount(
                id = "acc_mercado_pago",
                userId = userId,
                name = "Mercado Pago",
                accountType = FinancialAccountType.DIGITAL.name,
                initialBalance = 0.0,
                colorKey = "cyan",
                isDefault = true,
                isPreset = true,
                sortOrder = 5L
            )
        )
    }
}

@Immutable
@IgnoreExtraProperties
data class AccountTransfer(
    @DocumentId val id: String = "",
    val userId: String = "",
    val fromAccountId: String = "",
    val fromAccountName: String = "",
    val toAccountId: String = "",
    val toAccountName: String = "",
    val amount: Double = 0.0,
    val dateMillis: Long = 0L,
    val note: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun toCreateMap(authenticatedUserId: String): Map<String, Any> = mapOf(
        "userId" to authenticatedUserId,
        "fromAccountId" to fromAccountId.trim().take(128),
        "fromAccountName" to fromAccountName.trim().take(80),
        "toAccountId" to toAccountId.trim().take(128),
        "toAccountName" to toAccountName.trim().take(80),
        "amount" to amount.coerceAtLeast(0.01),
        "dateMillis" to dateMillis.coerceAtLeast(0L),
        "note" to note.trim().take(200),
        "createdAt" to FieldValue.serverTimestamp(),
        "updatedAt" to FieldValue.serverTimestamp()
    )
}

@Immutable
@IgnoreExtraProperties
data class ProductionPreset(
    @DocumentId val id: String = "",
    val userId: String = "",
    val pointName: String = "",
    val presentationLabel: String = "",
    val totalPieces: Long = 0L,
    val distributionJson: String = "",
    val pointOfSale: String = pointName,
    val presentation: String = presentationLabel.ifBlank { if (totalPieces > 0L) totalPieces.toString() else "" },
    val distribution: Map<String, Long> = parseDistributionLong(distributionJson),
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun normalized(): ProductionPreset {
        if (isBoardConfigPreset(this)) {
            return copy(
                id = ACTIVE_BOARD_CONFIG_ID,
                pointName = ACTIVE_BOARD_POINT_NAME,
                pointOfSale = ACTIVE_BOARD_POINT_NAME,
                presentationLabel = "ACTIVE_SELECTIONS",
                presentation = "ACTIVE_SELECTIONS",
                totalPieces = 0L,
                distribution = emptyMap(),
                distributionJson = distributionJson.trim().take(4000)
            )
        }
        val resolvedPoint = pointOfSale.ifBlank { pointName }.trim().uppercase()
        val resolvedDist = if (distribution.isNotEmpty()) distribution else parseDistributionLong(distributionJson)
        val resolvedTotal = if (resolvedDist.isNotEmpty()) resolvedDist.values.sum() else totalPieces
        val resolvedPres = presentation.ifBlank { presentationLabel }.ifBlank {
            if (resolvedTotal > 0L) resolvedTotal.toString() else ""
        }.trim()
        val resolvedJson = if (distributionJson.isNotBlank()) distributionJson else encodeDistributionLong(resolvedDist)
        return copy(
            pointName = resolvedPoint,
            pointOfSale = resolvedPoint,
            presentationLabel = resolvedPres,
            presentation = resolvedPres,
            totalPieces = resolvedTotal,
            distribution = resolvedDist,
            distributionJson = resolvedJson
        )
    }

    fun parseDistribution(): Map<String, Int> {
        val map = if (distribution.isNotEmpty()) distribution else parseDistributionLong(distributionJson)
        return map.mapValues { (_, v) -> v.toInt().coerceAtLeast(0) }
    }

    fun toCreateMap(authenticatedUserId: String): Map<String, Any> {
        if (isBoardConfigPreset(this)) {
            return mapOf(
                "userId" to authenticatedUserId,
                "pointName" to ACTIVE_BOARD_POINT_NAME,
                "presentationLabel" to "ACTIVE_SELECTIONS",
                "totalPieces" to 0L,
                "distributionJson" to distributionJson.trim().take(4000),
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
        }
        val resolvedPoint = pointOfSale.ifBlank { pointName }.trim().ifBlank { "PUNTO" }.take(80)
        val resolvedDist = if (distribution.isNotEmpty()) distribution else parseDistributionLong(distributionJson)
        val resolvedTotal = (if (resolvedDist.isNotEmpty()) resolvedDist.values.sum() else totalPieces).coerceAtLeast(0L)
        val resolvedPres = presentation.ifBlank { presentationLabel }.trim().ifBlank { resolvedTotal.toString() }.take(80)
        val resolvedJson = (if (distribution.isNotEmpty()) encodeDistributionLong(distribution) else distributionJson).trim().take(4000)
        return mapOf(
            "userId" to authenticatedUserId,
            "pointName" to resolvedPoint,
            "presentationLabel" to resolvedPres,
            "totalPieces" to resolvedTotal,
            "distributionJson" to resolvedJson,
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp()
        )
    }

    fun toUpdateMap(): Map<String, Any> {
        if (isBoardConfigPreset(this)) {
            return mapOf(
                "pointName" to ACTIVE_BOARD_POINT_NAME,
                "presentationLabel" to "ACTIVE_SELECTIONS",
                "totalPieces" to 0L,
                "distributionJson" to distributionJson.trim().take(4000),
                "updatedAt" to FieldValue.serverTimestamp()
            )
        }
        val resolvedPoint = pointOfSale.ifBlank { pointName }.trim().ifBlank { "PUNTO" }.take(80)
        val resolvedDist = if (distribution.isNotEmpty()) distribution else parseDistributionLong(distributionJson)
        val resolvedTotal = (if (resolvedDist.isNotEmpty()) resolvedDist.values.sum() else totalPieces).coerceAtLeast(0L)
        val resolvedPres = presentation.ifBlank { presentationLabel }.trim().ifBlank { resolvedTotal.toString() }.take(80)
        val resolvedJson = (if (distribution.isNotEmpty()) encodeDistributionLong(distribution) else distributionJson).trim().take(4000)
        return mapOf(
            "pointName" to resolvedPoint,
            "presentationLabel" to resolvedPres,
            "totalPieces" to resolvedTotal,
            "distributionJson" to resolvedJson,
            "updatedAt" to FieldValue.serverTimestamp()
        )
    }

    companion object {
        const val ACTIVE_BOARD_CONFIG_ID = "preset_active_board_config"
        const val ACTIVE_BOARD_POINT_NAME = "__BOARD_CONFIG__"
        private const val BOARD_JSON_PREFIX = "__BOARD_V1__"

        fun isBoardConfigPreset(preset: ProductionPreset): Boolean {
            return preset.id == ACTIVE_BOARD_CONFIG_ID ||
                preset.pointName == ACTIVE_BOARD_POINT_NAME ||
                preset.pointOfSale == ACTIVE_BOARD_POINT_NAME ||
                preset.distributionJson.startsWith(BOARD_JSON_PREFIX)
        }

        const val DEFAULT_PRODUCTION_WA_NAME = "Marlencita ♥"
        const val DEFAULT_PRODUCTION_WA_PHONE = "6564660429"

        fun encodeBoardBatchSelections(
            batches: Map<Int, Map<String, String?>>,
            presetsById: Map<String, ProductionPreset> = emptyMap(),
            whatsappPhone: String = DEFAULT_PRODUCTION_WA_PHONE,
            whatsappName: String = DEFAULT_PRODUCTION_WA_NAME,
            styleEncoded: String = "",
            hiddenComidas: List<String> = emptyList(),
            customComidas: List<String> = emptyList()
        ): String {
            fun encodeSlot(map: Map<String, String?>): String {
                return map.entries
                    .filter { !it.key.isBlank() && !it.value.isNullOrBlank() }
                    .sortedBy { it.key }
                    .joinToString(",") { (posKey, presetId) ->
                        val idClean = presetId.orEmpty().replace(",", "").replace("|", "").replace("=", "").replace("~", "")
                        val presClean = presetsById[presetId]?.presentation.orEmpty().replace(",", "").replace("|", "").replace("=", "").replace("~", "")
                        if (presClean.isNotBlank()) "$posKey=$idClean~$presClean" else "$posKey=$idClean"
                    }
            }
            fun encodeComidaList(items: List<String>): String {
                return items
                    .map { it.trim().replace("|", "").replace(",", "").replace(":", "") }
                    .filter { it.isNotBlank() }
                    .distinctBy { it.lowercase(Locale.ROOT) }
                    .joinToString(",")
                    .take(400)
            }
            val maxBatch = maxOf(3, batches.keys.maxOrNull() ?: 3).coerceAtMost(8)
            val batchSegments = (1..maxBatch).joinToString("|") { b ->
                "H$b:${encodeSlot(batches[b].orEmpty())}"
            }
            val cleanPhone = whatsappPhone.filter { it.isDigit() || it == '+' }.take(20)
            val cleanName = whatsappName.trim().replace("|", "").take(60)
            val cleanStyle = styleEncoded.trim().replace("|", "").take(180)
            val cleanHidden = encodeComidaList(hiddenComidas)
            val cleanCustom = encodeComidaList(customComidas)
            val waSegment = if (cleanPhone.isNotBlank()) "|WA:$cleanPhone" else ""
            val wnSegment = if (cleanName.isNotBlank()) "|WN:$cleanName" else ""
            val stSegment = if (cleanStyle.isNotBlank()) "|ST:$cleanStyle" else ""
            val hcSegment = if (cleanHidden.isNotBlank()) "|HC:$cleanHidden" else ""
            val ccSegment = if (cleanCustom.isNotBlank()) "|CC:$cleanCustom" else ""
            return "$BOARD_JSON_PREFIX|$batchSegments$waSegment$wnSegment$stSegment$hcSegment$ccSegment".take(4000)
        }

        fun encodeBoardSelections(
            h1: Map<String, String?>,
            h2: Map<String, String?>,
            h3: Map<String, String?>,
            presetsById: Map<String, ProductionPreset> = emptyMap(),
            whatsappPhone: String = DEFAULT_PRODUCTION_WA_PHONE,
            whatsappName: String = DEFAULT_PRODUCTION_WA_NAME,
            styleEncoded: String = "",
            hiddenComidas: List<String> = emptyList(),
            customComidas: List<String> = emptyList()
        ): String {
            return encodeBoardBatchSelections(
                batches = mapOf(1 to h1, 2 to h2, 3 to h3),
                presetsById = presetsById,
                whatsappPhone = whatsappPhone,
                whatsappName = whatsappName,
                styleEncoded = styleEncoded,
                hiddenComidas = hiddenComidas,
                customComidas = customComidas
            )
        }

        fun decodeBoardWhatsAppPhone(rawJson: String): String {
            if (!rawJson.startsWith(BOARD_JSON_PREFIX)) return ""
            rawJson.split("|").forEach { segment ->
                if (segment.startsWith("WA:")) {
                    return segment.removePrefix("WA:").trim()
                }
            }
            return ""
        }

        fun decodeBoardWhatsAppName(rawJson: String): String {
            if (!rawJson.startsWith(BOARD_JSON_PREFIX)) return ""
            rawJson.split("|").forEach { segment ->
                if (segment.startsWith("WN:")) {
                    return segment.removePrefix("WN:").trim()
                }
            }
            return ""
        }

        fun decodeBoardTableStyle(rawJson: String): String {
            if (!rawJson.startsWith(BOARD_JSON_PREFIX)) return ""
            rawJson.split("|").forEach { segment ->
                if (segment.startsWith("ST:")) {
                    return segment.removePrefix("ST:").trim()
                }
            }
            return ""
        }

        fun decodeBoardHiddenComidas(rawJson: String): List<String> {
            if (!rawJson.startsWith(BOARD_JSON_PREFIX)) return emptyList()
            rawJson.split("|").forEach { segment ->
                if (segment.startsWith("HC:")) {
                    return segment.removePrefix("HC:")
                        .split(",")
                        .map { it.trim() }
                        .filter { it.isNotBlank() }
                        .distinctBy { it.lowercase(Locale.ROOT) }
                }
            }
            return emptyList()
        }

        fun decodeBoardCustomComidas(rawJson: String): List<String> {
            if (!rawJson.startsWith(BOARD_JSON_PREFIX)) return emptyList()
            rawJson.split("|").forEach { segment ->
                if (segment.startsWith("CC:")) {
                    return segment.removePrefix("CC:")
                        .split(",")
                        .map { it.trim() }
                        .filter { it.isNotBlank() }
                        .distinctBy { it.lowercase(Locale.ROOT) }
                }
            }
            return emptyList()
        }

        fun decodeBoardBatchSelections(
            rawJson: String,
            availablePresets: List<ProductionPreset>
        ): Map<Int, Map<String, String>>? {
            if (!rawJson.startsWith(BOARD_JSON_PREFIX)) return null
            val presetById = availablePresets.associateBy { it.id }
            fun parseSlot(slotBody: String): Map<String, String> {
                if (slotBody.isBlank()) return emptyMap()
                val out = linkedMapOf<String, String>()
                slotBody.split(",").forEach { pairStr ->
                    val eqIdx = pairStr.indexOf('=')
                    if (eqIdx > 0) {
                        val posKey = canonicalPosKey(pairStr.substring(0, eqIdx).trim())
                        val rhs = pairStr.substring(eqIdx + 1).trim()
                        val parts = rhs.split("~")
                        val savedId = parts.getOrNull(0).orEmpty().trim()
                        val savedPres = parts.getOrNull(1).orEmpty().trim()
                        val resolvedPreset = when {
                            savedId.isNotBlank() && presetById.containsKey(savedId) -> presetById[savedId]
                            savedPres.isNotBlank() -> availablePresets.firstOrNull {
                                canonicalPosKey(it.pointOfSale) == posKey && it.presentation == savedPres
                            }
                            else -> availablePresets.firstOrNull { it.id == savedId }
                        }
                        val finalId = resolvedPreset?.id ?: savedId
                        if (posKey.isNotBlank() && finalId.isNotBlank()) {
                            out[posKey] = finalId
                        }
                    }
                }
                return out
            }
            val result = linkedMapOf<Int, Map<String, String>>()
            val hPrefixRegex = Regex("""^H(\d+):(.*)$""")
            rawJson.split("|").forEach { segment ->
                val match = hPrefixRegex.find(segment)
                if (match != null) {
                    val batchIndex = match.groupValues[1].toIntOrNull()
                    val body = match.groupValues[2]
                    if (batchIndex != null && batchIndex in 1..8) {
                        result[batchIndex] = parseSlot(body)
                    }
                }
            }
            return result
        }

        fun decodeBoardSelections(
            rawJson: String,
            availablePresets: List<ProductionPreset>
        ): Triple<Map<String, String>, Map<String, String>, Map<String, String>>? {
            val allBatches = decodeBoardBatchSelections(rawJson, availablePresets) ?: return null
            return Triple(
                allBatches[1].orEmpty(),
                allBatches[2].orEmpty(),
                allBatches[3].orEmpty()
            )
        }

        fun createBoardConfigPreset(
            userId: String,
            encodedSelectionsJson: String
        ): ProductionPreset {
            return ProductionPreset(
                id = ACTIVE_BOARD_CONFIG_ID,
                userId = userId,
                pointName = ACTIVE_BOARD_POINT_NAME,
                pointOfSale = ACTIVE_BOARD_POINT_NAME,
                presentationLabel = "ACTIVE_SELECTIONS",
                presentation = "ACTIVE_SELECTIONS",
                totalPieces = 0L,
                distribution = emptyMap(),
                distributionJson = encodedSelectionsJson.take(4000)
            )
        }

        val DEFAULT_COMIDAS = listOf(
            "Rajas",
            "Chile",
            "Frijoles",
            "Queso",
            "Requesón",
            "Mixtas",
            "Prensado",
            "Pella",
            "Choriso",
            "Choriqueso",
            "Chorichile"
        )

        fun parseDistributionLong(json: String): Map<String, Long> {
            if (json.isBlank() || json.startsWith(BOARD_JSON_PREFIX)) return emptyMap()
            val result = linkedMapOf<String, Long>()
            json.split("|").forEach { entry ->
                val parts = entry.split(":")
                if (parts.size == 2) {
                    val food = parts[0].trim()
                    val qty = parts[1].trim().toLongOrNull() ?: 0L
                    if (food.isNotEmpty() && !food.startsWith("__")) {
                        result[food] = qty.coerceAtLeast(0L)
                    }
                }
            }
            return result
        }

        fun encodeDistribution(map: Map<String, Int>): String {
            return map.entries.joinToString("|") { (k, v) ->
                "${k.replace("|", "").replace(":", "").trim()}:${v.coerceAtLeast(0)}"
            }.take(4000)
        }

        fun encodeDistributionLong(map: Map<String, Long>): String {
            return map.entries.joinToString("|") { (k, v) ->
                "${k.replace("|", "").replace(":", "").trim()}:${v.coerceAtLeast(0L)}"
            }.take(4000)
        }

        /**
         * Maps short codes and full Point of Sale names to a single canonical key to prevent duplicates:
         * CHEV = Jaco, COLO = Colonia, HUAR = Jacobo, JOSU = Josue, PEDI = Pedidos, RUTH = Ruth.
         */
        fun canonicalPosKey(raw: String): String {
            val norm = java.text.Normalizer.normalize(raw.trim().uppercase(Locale.ROOT), java.text.Normalizer.Form.NFD)
                .replace(Regex("\\p{InCombiningDiacriticalMarks}+"), "")
                .replace(Regex("^(?:PV:?\\s*|PUNTO(?:\\s+DE\\s+VENTA)?\\s+|LA\\s+|EL\\s+)"), "")
                .replace(Regex("\\s+"), " ")
                .trim()
            if (norm.isBlank()) return ""
            return when (norm) {
                "CHEV", "CHE", "JACO" -> "JACO"
                "COLO", "COL", "COLONIA" -> "COLONIA"
                "HUAR", "HUA", "HUARACHE", "JACOBO" -> "JACOBO"
                "JOSU", "JOS", "JOSUE" -> "JOSUE"
                "PEDI", "PED", "PEDIDOS", "PEDIDO" -> "PEDIDOS"
                "RUTH", "RUT" -> "RUTH"
                else -> {
                    val tokens = norm.replace(Regex("[^A-Z0-9]+"), " ").trim().split(" ")
                    when {
                        tokens.any { it == "COLONIA" || it == "COLO" } -> "COLONIA"
                        tokens.any { it == "JACO" || it == "CHEV" } -> "JACO"
                        tokens.any { it == "JACOBO" || it == "HUAR" || it == "HUARACHE" } -> "JACOBO"
                        tokens.any { it == "JOSUE" || it == "JOSU" } -> "JOSUE"
                        tokens.any { it == "PEDIDOS" || it == "PEDIDO" || it == "PEDI" } -> "PEDIDOS"
                        tokens.any { it == "RUTH" } -> "RUTH"
                        else -> norm
                    }
                }
            }
        }

        fun selectorCodeForPoint(raw: String): String {
            return when (canonicalPosKey(raw)) {
                "COLONIA" -> "COLO"
                "JACO" -> "CHEV"
                "JOSUE" -> "JOSU"
                "JACOBO" -> "HUAR"
                "PEDIDOS" -> "PEDI"
                "RUTH" -> "RUTH"
                else -> raw.trim().uppercase(Locale.ROOT).take(4).ifBlank { "PUNTO" }
            }
        }

        fun tableHeaderCodeForPoint(raw: String): String {
            return when (canonicalPosKey(raw)) {
                "COLONIA" -> "COL"
                "JACO" -> "CHE"
                "JOSUE" -> "JOS"
                "JACOBO" -> "HUA"
                "PEDIDOS" -> "PED"
                "RUTH" -> "RUT"
                else -> raw.trim().uppercase(Locale.ROOT).take(3).ifBlank { "PV" }
            }
        }

        fun displayPosNameForPoint(raw: String, activePoints: List<PointOfSale> = emptyList()): String {
            val key = canonicalPosKey(raw)
            val fromCatalog = activePoints.firstOrNull { canonicalPosKey(it.name) == key }?.name?.trim()
            if (!fromCatalog.isNullOrBlank()) return fromCatalog
            return when (key) {
                "COLONIA" -> "Colonia"
                "JACO" -> "Jaco"
                "JOSUE" -> "Josue"
                "JACOBO" -> "Jacobo"
                "PEDIDOS" -> "Pedidos"
                "RUTH" -> "Ruth"
                else -> raw.trim()
            }
        }

        fun defaultPresets(userId: String): List<ProductionPreset> = listOf(
            ProductionPreset(
                id = "preset_colo_64",
                userId = userId,
                pointName = "COLO",
                presentationLabel = "64",
                totalPieces = 64L,
                distributionJson = "Rajas:5|Chile:5|Frijoles:5|Queso:5|Requesón:4|Mixtas:5|Prensado:16|Pella:4|Choriso:5|Choriqueso:5|Chorichile:5"
            ).normalized(),
            ProductionPreset(
                id = "preset_chev_48",
                userId = userId,
                pointName = "CHEV",
                presentationLabel = "48",
                totalPieces = 48L,
                distributionJson = "Rajas:5|Chile:5|Frijoles:5|Queso:3|Requesón:0|Mixtas:2|Prensado:16|Pella:4|Choriso:0|Choriqueso:8|Chorichile:0"
            ).normalized(),
            ProductionPreset(
                id = "preset_josu_64",
                userId = userId,
                pointName = "JOSU",
                presentationLabel = "64",
                totalPieces = 64L,
                distributionJson = "Rajas:10|Chile:6|Frijoles:6|Queso:5|Requesón:4|Mixtas:4|Prensado:20|Pella:4|Choriso:0|Choriqueso:5|Chorichile:0"
            ).normalized(),
            ProductionPreset(
                id = "preset_huar_48",
                userId = userId,
                pointName = "HUAR",
                presentationLabel = "48",
                totalPieces = 48L,
                distributionJson = "Rajas:5|Chile:5|Frijoles:5|Queso:4|Requesón:2|Mixtas:3|Prensado:14|Pella:4|Choriso:2|Choriqueso:4|Chorichile:0"
            ).normalized(),
            ProductionPreset(
                id = "preset_pedi_32",
                userId = userId,
                pointName = "PEDI",
                presentationLabel = "32",
                totalPieces = 32L,
                distributionJson = "Rajas:3|Chile:3|Frijoles:4|Queso:3|Requesón:2|Mixtas:2|Prensado:10|Pella:2|Choriso:0|Choriqueso:3|Chorichile:0"
            ).normalized(),
            ProductionPreset(
                id = "preset_ruth_48",
                userId = userId,
                pointName = "RUTH",
                presentationLabel = "48",
                totalPieces = 48L,
                distributionJson = "Rajas:5|Chile:4|Frijoles:5|Queso:4|Requesón:2|Mixtas:4|Prensado:14|Pella:4|Choriso:2|Choriqueso:4|Chorichile:0"
            ).normalized()
        )

        /**
         * Canonical daily production breakdown for a single Point of Sale, matching ProductionScreen 1:1.
         */
        data class PointDailyProduction(
            val canonicalPosKey: String,
            val totalPieces: Long,
            val batchPieces: List<Pair<Int, Long>>
        ) {
            val breakdownLabel: String
                get() = batchPieces.joinToString(" + ") { (batch, qty) -> "H$batch: $qty" }
        }

        private fun normalizeComidaKey(raw: String): String =
            java.text.Normalizer.normalize(raw.trim().lowercase(Locale.ROOT), java.text.Normalizer.Form.NFD)
                .replace(Regex("\\p{InCombiningDiacriticalMarks}+"), "")
                .replace(Regex("\\s+"), " ")
                .trim()

        /**
         * Resolves active daily production assigned per Point of Sale using the exact same rules
         * as ProductionScreen (prioritizing ACTIVE_BOARD_CONFIG_ID, deduplicating presets,
         * excluding hiddenComidas, and reading batches H1..H6).
         */
        fun computeDailyProductionByPoint(
            productionPresets: List<ProductionPreset>,
            cachedBoardJson: String? = null
        ): Map<String, PointDailyProduction> {
            val boardConfig = productionPresets.firstOrNull { it.id == ACTIVE_BOARD_CONFIG_ID }
                ?: productionPresets.filter { isBoardConfigPreset(it) }
                    .maxByOrNull { it.updatedAt?.seconds ?: 0L }
            val effectiveJson = boardConfig?.distributionJson?.takeIf { it.isNotBlank() }
                ?: cachedBoardJson?.takeIf { it.isNotBlank() }

            val realFoodPresets = productionPresets
                .filterNot { isBoardConfigPreset(it) }
                .map { it.normalized() }
            val deduplicatedPresets = realFoodPresets.distinctBy { preset ->
                "${canonicalPosKey(preset.pointOfSale)}_${preset.presentation.trim().uppercase(Locale.ROOT)}"
            }
            val presetById = deduplicatedPresets.associateBy { it.id }

            val hiddenKeys = if (!effectiveJson.isNullOrBlank()) {
                decodeBoardHiddenComidas(effectiveJson).map { normalizeComidaKey(it) }.toSet()
            } else {
                emptySet()
            }

            fun visiblePiecesOf(preset: ProductionPreset): Long {
                val dist = preset.distribution
                if (dist.isEmpty()) return preset.totalPieces.coerceAtLeast(0L)
                return dist.entries
                    .filter { (comida, _) -> normalizeComidaKey(comida) !in hiddenKeys }
                    .sumOf { it.value.coerceAtLeast(0L) }
            }

            val batchesByPos = linkedMapOf<String, MutableList<Pair<Int, Long>>>()

            if (!effectiveJson.isNullOrBlank()) {
                val decodedBatches = decodeBoardBatchSelections(effectiveJson, deduplicatedPresets).orEmpty()
                for (batchNum in 1..8) {
                    val batchMap = decodedBatches[batchNum].orEmpty()
                    batchMap.forEach { (rawKey, presetId) ->
                        val cKey = canonicalPosKey(rawKey)
                        val preset = presetById[presetId]
                            ?: realFoodPresets.firstOrNull { it.id == presetId }
                        if (cKey.isNotBlank() && preset != null) {
                            val pieces = visiblePiecesOf(preset)
                            if (pieces > 0L) {
                                batchesByPos.getOrPut(cKey) { mutableListOf() }.add(batchNum to pieces)
                            }
                        }
                    }
                }
            } else {
                // Default initial board layout matching ProductionScreen when no board config has been saved yet
                listOf("COLONIA" to (1 to "64"), "JACO" to (2 to "48"), "JOSUE" to (2 to "64")).forEach { (cKey, batchPres) ->
                    val (batchNum, preferredPres) = batchPres
                    val preset = deduplicatedPresets.firstOrNull {
                        canonicalPosKey(it.pointOfSale) == cKey && it.presentation == preferredPres
                    } ?: deduplicatedPresets.firstOrNull {
                        canonicalPosKey(it.pointOfSale) == cKey
                    }
                    if (preset != null) {
                        val pieces = visiblePiecesOf(preset)
                        if (pieces > 0L) {
                            batchesByPos.getOrPut(cKey) { mutableListOf() }.add(batchNum to pieces)
                        }
                    }
                }
            }

            return batchesByPos.mapValues { (cKey, list) ->
                PointDailyProduction(
                    canonicalPosKey = cKey,
                    totalPieces = list.sumOf { it.second },
                    batchPieces = list.sortedBy { it.first }
                )
            }
        }
    }
}

enum class PaymentFrequencyType(val label: String) {
    WEEKLY("Semanal"),
    BIWEEKLY("Quincenal"),
    MONTHLY("Mensual")
}

enum class AttendanceDayState(val code: String, val label: String, val multiplier: Double) {
    UNASSIGNED("", "En blanco", 0.0),
    PRESENT("A", "Asistió", 1.0),
    ABSENT("F", "Falta", 0.0),
    HALF_DAY("M", "Medio día", 0.5),
    REST("D", "Descanso", 1.0)
}

@Immutable
data class PayrollAdvanceItem(
    val id: String = "",
    val dateMillis: Long = 0L,
    val amount: Double = 0.0,
    val reason: String = "",
    val year: Long = 2026L,
    val weekOfYear: Long = 1L
)

@Immutable
data class EmployeeActivePeriod(
    val startWeekCode: Long,
    val endWeekCode: Long? = null
)

@Immutable
@IgnoreExtraProperties
data class EmployeeRecord(
    @DocumentId val id: String = "",
    val userId: String = "",
    val name: String = "",
    val role: String = "Producción",
    val phone: String = "",
    val baseSalary: Double = 0.0,
    val dailySalary: Double = 0.0,
    val paymentFrequency: String = PaymentFrequencyType.WEEKLY.name,
    val assignedPosName: String = "",
    val attendanceJson: String = "",
    @get:PropertyName("isActive") val isActive: Boolean = true,
    val assignedPointOfSale: String = assignedPosName,
    val attendance: Map<String, String> = parseAttendanceMap(attendanceJson),
    val weeklyAttendance: Map<String, Map<String, String>> = parseWeeklyAttendanceMap(attendanceJson),
    val advances: List<PayrollAdvanceItem> = parseAdvancesList(attendanceJson),
    val bonuses: Double = parseDoubleMeta(attendanceJson, "__BONUSES"),
    val deductions: Double = parseDoubleMeta(attendanceJson, "__DEDUCTIONS"),
    val notes: String = parseStringMeta(attendanceJson, "__NOTES"),
    val hireDateMillis: Long = parseLongMeta(attendanceJson, "__HIRE"),
    val whatsappPhone: String = parseStringMeta(attendanceJson, "__WA").ifBlank { phone },
    val email: String = parseStringMeta(attendanceJson, "__EMAIL").trim().lowercase(Locale.ROOT),
    val activePeriods: List<EmployeeActivePeriod> = parseActivePeriods(attendanceJson),
    val hasActivePeriodHistory: Boolean = parseBooleanMeta(attendanceJson, "__ACTP_TRACKED", false) ||
        activePeriods.isNotEmpty(),
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    /**
     * Returns the employee's preferred WhatsApp number, falling back to [phone] for legacy records.
     */
    fun resolvedWhatsAppPhone(): String = whatsappPhone.trim().ifBlank { phone.trim() }

    /**
     * Returns the employee's normalized lowercase Google email used for POS employee login.
     */
    fun resolvedEmail(): String =
        email.trim().ifBlank { parseStringMeta(attendanceJson, "__EMAIL").trim() }.lowercase(Locale.ROOT)
    /**
     * Returns true if this employee was marked active during the specified (year, weekOfYear).
     * Uses tracked activePeriods when available so reactivating an employee never backfills
     * weeks during which they were inactive.
     */
    fun isActiveInWeek(year: Long, weekOfYear: Long): Boolean {
        val targetCode = toWeekCode(year, weekOfYear)
        val trackedPeriods = if (activePeriods.isNotEmpty() || hasActivePeriodHistory) {
            activePeriods
        } else {
            parseActivePeriods(attendanceJson)
        }
        val isTracked = hasActivePeriodHistory ||
            trackedPeriods.isNotEmpty() ||
            parseBooleanMeta(attendanceJson, "__ACTP_TRACKED", false)

        if (isTracked) {
            return trackedPeriods.any { period ->
                targetCode >= period.startWeekCode &&
                    (period.endWeekCode == null || targetCode <= period.endWeekCode)
            }
        }
        if (!isActive) return false
        val startMillis = hireDateMillis.takeIf { it > 0L } ?: createdAt?.toDate()?.time ?: 0L
        if (startMillis > 0L) {
            val (sY, sW) = LedgerTransaction.computeYearAndWeek(startMillis)
            if (targetCode < toWeekCode(sY, sW)) return false
        }
        return true
    }

    /**
     * Transitions this employee's active/inactive status at [referenceMillis] while recording
     * exact week-level active intervals so inactive gaps stay excluded permanently.
     */
    fun withActiveStatusTransition(
        newActive: Boolean,
        referenceMillis: Long = System.currentTimeMillis(),
        hasActivityInReferenceWeek: Boolean = false
    ): EmployeeRecord {
        val (curY, curW) = LedgerTransaction.computeYearAndWeek(referenceMillis)
        val curCode = toWeekCode(curY, curW)
        val (prevY, prevW) = previousWeek(curY, curW)
        val prevCode = toWeekCode(prevY, prevW)

        val currentPeriods = if (activePeriods.isNotEmpty() || hasActivePeriodHistory) {
            activePeriods
        } else {
            parseActivePeriods(attendanceJson)
        }
        val alreadyTracked = hasActivePeriodHistory ||
            currentPeriods.isNotEmpty() ||
            parseBooleanMeta(attendanceJson, "__ACTP_TRACKED", false)

        val periods = when {
            alreadyTracked -> currentPeriods.sortedBy { it.startWeekCode }.toMutableList()
            isActive -> {
                // Legacy active employee being tracked for the first time: anchor from earliest known date
                val candidateCodes = mutableListOf<Long>()
                val startMillis = hireDateMillis.takeIf { it > 0L } ?: createdAt?.toDate()?.time ?: 0L
                if (startMillis > 0L) {
                    val (sY, sW) = LedgerTransaction.computeYearAndWeek(startMillis)
                    candidateCodes.add(toWeekCode(sY, sW))
                }
                weeklyAttendance.keys.forEach { wKey ->
                    parseWeekKeyToCode(wKey)?.let { candidateCodes.add(it) }
                }
                advances.forEach { adv ->
                    if (adv.year in 2001L..2100L && adv.weekOfYear in 1L..53L) {
                        candidateCodes.add(toWeekCode(adv.year, adv.weekOfYear))
                    }
                }
                val startCode = (candidateCodes.minOrNull() ?: curCode).coerceAtMost(curCode)
                mutableListOf(EmployeeActivePeriod(startWeekCode = startCode, endWeekCode = null))
            }
            else -> {
                // Legacy inactive employee: do NOT backfill inactive weeks; start fresh when reactivated
                mutableListOf()
            }
        }

        if (!newActive) {
            val closeCode = if (hasActivityInReferenceWeek) curCode else prevCode
            val updated = mutableListOf<EmployeeActivePeriod>()
            periods.forEach { p ->
                if (p.endWeekCode == null) {
                    if (closeCode >= p.startWeekCode) {
                        updated.add(p.copy(endWeekCode = closeCode))
                    }
                } else {
                    updated.add(p)
                }
            }
            return copy(
                isActive = false,
                activePeriods = updated.takeLast(20),
                hasActivePeriodHistory = true
            ).normalized()
        } else {
            val hasOpen = periods.any { it.endWeekCode == null }
            val updated = if (hasOpen) {
                periods
            } else {
                val last = periods.lastOrNull()
                if (last != null && last.endWeekCode != null &&
                    (last.endWeekCode >= curCode || isNextWeek(last.endWeekCode, curCode))
                ) {
                    // Re-activated in the same or immediately adjacent week -> merge cleanly
                    periods.dropLast(1) + last.copy(endWeekCode = null)
                } else {
                    periods + EmployeeActivePeriod(startWeekCode = curCode, endWeekCode = null)
                }
            }
            return copy(
                isActive = true,
                activePeriods = updated.takeLast(20),
                hasActivePeriodHistory = true
            ).normalized()
        }
    }
    /**
     * Returns the attendance map for a specific (year, weekOfYear).
     * At the start of a new week, if no attendance has been assigned yet for that week,
     * returns an empty map so all Monday–Saturday cards start blank.
     */
    fun getAttendanceForWeek(year: Long, weekOfYear: Long, isCurrentWeek: Boolean = false): Map<String, String> {
        val key = "${year}_${weekOfYear}"
        return weeklyAttendance[key] ?: emptyMap()
    }

    fun getAdvancesForWeek(year: Long, weekOfYear: Long): List<PayrollAdvanceItem> {
        return advances.filter { it.year == year && it.weekOfYear == weekOfYear }
    }

    fun withAddedAdvance(advance: PayrollAdvanceItem): EmployeeRecord {
        val updatedAdvances = (advances.filterNot { it.id == advance.id } + advance).takeLast(60)
        return copy(advances = updatedAdvances).normalized()
    }

    fun withRemovedAdvance(advanceId: String): EmployeeRecord {
        if (advanceId.isBlank()) return this
        val updatedAdvances = advances.filterNot { it.id == advanceId }
        return copy(advances = updatedAdvances).normalized()
    }

    fun withUpdatedWeekAttendance(
        year: Long,
        weekOfYear: Long,
        weekMap: Map<String, String>,
        updateCurrentAttendance: Boolean = true
    ): EmployeeRecord {
        val key = "${year}_${weekOfYear}"
        val cleanedWeekMap = weekMap.filterValues {
            it == AttendanceDayState.PRESENT.name || it == AttendanceDayState.ABSENT.name
        }
        val updatedWeekly = LinkedHashMap(weeklyAttendance).apply {
            if (cleanedWeekMap.isEmpty()) {
                remove(key)
            } else {
                put(key, cleanedWeekMap)
            }
        }
        val updatedCurrent = if (updateCurrentAttendance) cleanedWeekMap else attendance
        return copy(
            attendance = updatedCurrent,
            weeklyAttendance = updatedWeekly
        ).normalized()
    }

    fun normalized(): EmployeeRecord {
        val resolvedPos = assignedPointOfSale.ifBlank { assignedPosName }
        val resolvedAtt = if (attendance.isNotEmpty()) attendance else parseAttendanceMap(attendanceJson)
        val resolvedWeekly = if (weeklyAttendance.isNotEmpty()) weeklyAttendance else parseWeeklyAttendanceMap(attendanceJson)
        val resolvedAdvances = if (advances.isNotEmpty()) advances else parseAdvancesList(attendanceJson)
        val resolvedBonuses = if (bonuses > 0.0) bonuses else parseDoubleMeta(attendanceJson, "__BONUSES")
        val resolvedDeductions = if (deductions > 0.0) deductions else parseDoubleMeta(attendanceJson, "__DEDUCTIONS")
        val resolvedNotes = notes.ifBlank { parseStringMeta(attendanceJson, "__NOTES") }
        val resolvedHire = if (hireDateMillis > 0L) hireDateMillis else parseLongMeta(attendanceJson, "__HIRE")
        val resolvedWa = whatsappPhone.trim().ifBlank {
            parseStringMeta(attendanceJson, "__WA").trim().ifBlank { phone.trim() }
        }
        val resolvedEmail = email.trim().ifBlank {
            parseStringMeta(attendanceJson, "__EMAIL").trim()
        }.lowercase(Locale.ROOT)
        val resolvedPhone = phone.trim().ifBlank { resolvedWa }
        val resolvedActivePeriods = if (activePeriods.isNotEmpty() || hasActivePeriodHistory) {
            activePeriods
        } else {
            parseActivePeriods(attendanceJson)
        }
        val resolvedHasHistory = hasActivePeriodHistory ||
            resolvedActivePeriods.isNotEmpty() ||
            parseBooleanMeta(attendanceJson, "__ACTP_TRACKED", false)
        val resolvedJson = encodeAttendancePayload(
            attendance = resolvedAtt,
            weeklyAttendance = resolvedWeekly,
            advances = resolvedAdvances,
            bonuses = resolvedBonuses,
            deductions = resolvedDeductions,
            notes = resolvedNotes,
            hireDateMillis = resolvedHire,
            isActive = isActive,
            activePeriods = resolvedActivePeriods,
            hasActivePeriodHistory = resolvedHasHistory,
            whatsappPhone = resolvedWa,
            email = resolvedEmail
        )
        return copy(
            phone = resolvedPhone,
            whatsappPhone = resolvedWa,
            email = resolvedEmail,
            assignedPosName = resolvedPos,
            assignedPointOfSale = resolvedPos,
            attendance = resolvedAtt,
            weeklyAttendance = resolvedWeekly,
            advances = resolvedAdvances,
            bonuses = resolvedBonuses,
            deductions = resolvedDeductions,
            notes = resolvedNotes,
            hireDateMillis = resolvedHire,
            activePeriods = resolvedActivePeriods,
            hasActivePeriodHistory = resolvedHasHistory,
            attendanceJson = resolvedJson
        )
    }

    fun toCreateMap(authenticatedUserId: String): Map<String, Any> {
        val resolvedPos = assignedPointOfSale.ifBlank { assignedPosName }.trim().take(100)
        val resolvedAtt = if (attendance.isNotEmpty()) attendance else parseAttendanceMap(attendanceJson)
        val resolvedWeekly = if (weeklyAttendance.isNotEmpty()) weeklyAttendance else parseWeeklyAttendanceMap(attendanceJson)
        val resolvedAdvances = if (advances.isNotEmpty()) advances else parseAdvancesList(attendanceJson)
        val resolvedWa = whatsappPhone.trim().ifBlank {
            parseStringMeta(attendanceJson, "__WA").trim().ifBlank { phone.trim() }
        }.take(40)
        val resolvedEmail = email.trim().ifBlank {
            parseStringMeta(attendanceJson, "__EMAIL").trim()
        }.lowercase(Locale.ROOT).take(128)
        val resolvedPhone = phone.trim().ifBlank { resolvedWa }.take(40)
        val resolvedActivePeriods = if (activePeriods.isNotEmpty() || hasActivePeriodHistory) {
            activePeriods
        } else {
            parseActivePeriods(attendanceJson)
        }
        val resolvedHasHistory = hasActivePeriodHistory ||
            resolvedActivePeriods.isNotEmpty() ||
            parseBooleanMeta(attendanceJson, "__ACTP_TRACKED", false)
        val resolvedJson = encodeAttendancePayload(
            attendance = resolvedAtt,
            weeklyAttendance = resolvedWeekly,
            advances = resolvedAdvances,
            bonuses = bonuses,
            deductions = deductions,
            notes = notes,
            hireDateMillis = hireDateMillis,
            isActive = isActive,
            activePeriods = resolvedActivePeriods,
            hasActivePeriodHistory = resolvedHasHistory,
            whatsappPhone = resolvedWa,
            email = resolvedEmail
        )
        val resolvedFreq = if (paymentFrequency in listOf("WEEKLY", "BIWEEKLY", "DAILY")) paymentFrequency else "WEEKLY"
        return mapOf(
            "userId" to authenticatedUserId,
            "name" to name.trim().ifBlank { "Empleado" }.take(120),
            "role" to role.trim().ifBlank { "General" }.take(100),
            "phone" to resolvedPhone,
            "baseSalary" to baseSalary.coerceAtLeast(0.0),
            "dailySalary" to dailySalary.coerceAtLeast(0.0),
            "paymentFrequency" to resolvedFreq,
            "assignedPosName" to resolvedPos,
            "attendanceJson" to resolvedJson,
            "isActive" to isActive,
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp()
        )
    }

    fun toUpdateMap(): Map<String, Any> {
        val resolvedPos = assignedPointOfSale.ifBlank { assignedPosName }.trim().take(100)
        val resolvedAtt = if (attendance.isNotEmpty()) attendance else parseAttendanceMap(attendanceJson)
        val resolvedWeekly = if (weeklyAttendance.isNotEmpty()) weeklyAttendance else parseWeeklyAttendanceMap(attendanceJson)
        val resolvedAdvances = if (advances.isNotEmpty()) advances else parseAdvancesList(attendanceJson)
        val resolvedWa = whatsappPhone.trim().ifBlank {
            parseStringMeta(attendanceJson, "__WA").trim().ifBlank { phone.trim() }
        }.take(40)
        val resolvedEmail = email.trim().ifBlank {
            parseStringMeta(attendanceJson, "__EMAIL").trim()
        }.lowercase(Locale.ROOT).take(128)
        val resolvedPhone = phone.trim().ifBlank { resolvedWa }.take(40)
        val resolvedActivePeriods = if (activePeriods.isNotEmpty() || hasActivePeriodHistory) {
            activePeriods
        } else {
            parseActivePeriods(attendanceJson)
        }
        val resolvedHasHistory = hasActivePeriodHistory ||
            resolvedActivePeriods.isNotEmpty() ||
            parseBooleanMeta(attendanceJson, "__ACTP_TRACKED", false)
        val resolvedJson = encodeAttendancePayload(
            attendance = resolvedAtt,
            weeklyAttendance = resolvedWeekly,
            advances = resolvedAdvances,
            bonuses = bonuses,
            deductions = deductions,
            notes = notes,
            hireDateMillis = hireDateMillis,
            isActive = isActive,
            activePeriods = resolvedActivePeriods,
            hasActivePeriodHistory = resolvedHasHistory,
            whatsappPhone = resolvedWa,
            email = resolvedEmail
        )
        val resolvedFreq = if (paymentFrequency in listOf("WEEKLY", "BIWEEKLY", "DAILY")) paymentFrequency else "WEEKLY"
        return mapOf(
            "name" to name.trim().ifBlank { "Empleado" }.take(120),
            "role" to role.trim().ifBlank { "General" }.take(100),
            "phone" to resolvedPhone,
            "baseSalary" to baseSalary.coerceAtLeast(0.0),
            "dailySalary" to dailySalary.coerceAtLeast(0.0),
            "paymentFrequency" to resolvedFreq,
            "assignedPosName" to resolvedPos,
            "attendanceJson" to resolvedJson,
            "isActive" to isActive,
            "updatedAt" to FieldValue.serverTimestamp()
        )
    }

    companion object {
        fun weekKey(year: Long, weekOfYear: Long): String = "${year}_${weekOfYear}"

        fun parseAttendanceMap(json: String): Map<String, String> {
            if (json.isBlank()) return emptyMap()
            val map = linkedMapOf<String, String>()
            json.split("|").forEach { part ->
                val idx = part.indexOf(':')
                if (idx > 0) {
                    val k = part.substring(0, idx).trim()
                    val v = part.substring(idx + 1).trim()
                    if (!k.startsWith("__") && k.isNotEmpty()) {
                        map[k] = v
                    }
                }
            }
            return map
        }

        fun parseWeeklyAttendanceMap(json: String): Map<String, Map<String, String>> {
            if (json.isBlank()) return emptyMap()
            val result = linkedMapOf<String, Map<String, String>>()
            val prefix = "__WEEK_"
            json.split("|").forEach { part ->
                if (part.startsWith(prefix)) {
                    val idx = part.indexOf(':')
                    if (idx > prefix.length) {
                        val weekKey = part.substring(prefix.length, idx).trim()
                        val rawDays = part.substring(idx + 1).trim()
                        val dayMap = linkedMapOf<String, String>()
                        rawDays.split(",").forEach { entry ->
                            val eqIdx = entry.indexOf('=')
                            if (eqIdx > 0) {
                                val dKey = entry.substring(0, eqIdx).trim()
                                val dVal = entry.substring(eqIdx + 1).trim()
                                if (dKey.isNotEmpty() && dVal.isNotEmpty()) {
                                    dayMap[dKey] = dVal
                                }
                            }
                        }
                        if (weekKey.isNotEmpty() && dayMap.isNotEmpty()) {
                            result[weekKey] = dayMap
                        }
                    }
                }
            }
            return result
        }

        fun parseAdvancesList(json: String): List<PayrollAdvanceItem> {
            if (json.isBlank()) return emptyList()
            val prefix = "__ADV:"
            val list = mutableListOf<PayrollAdvanceItem>()
            json.split("|").forEach { part ->
                if (part.startsWith(prefix)) {
                    val payload = part.removePrefix(prefix)
                    val tokens = payload.split("~")
                    if (tokens.size >= 5) {
                        val id = tokens[0].trim()
                        val dateMillis = tokens[1].toLongOrNull() ?: 0L
                        val amount = tokens[2].toDoubleOrNull() ?: 0.0
                        val year = tokens[3].toLongOrNull() ?: 2026L
                        val week = tokens[4].toLongOrNull() ?: 1L
                        val reason = if (tokens.size >= 6) tokens.subList(5, tokens.size).joinToString(" ").trim() else ""
                        if (id.isNotBlank() && amount > 0.0) {
                            list.add(
                                PayrollAdvanceItem(
                                    id = id,
                                    dateMillis = dateMillis,
                                    amount = amount,
                                    reason = reason,
                                    year = year,
                                    weekOfYear = week
                                )
                            )
                        }
                    }
                }
            }
            return list
        }

        fun parseDoubleMeta(json: String, key: String): Double {
            if (json.isBlank()) return 0.0
            val prefix = "$key:"
            return json.split("|").firstOrNull { it.startsWith(prefix) }
                ?.removePrefix(prefix)?.toDoubleOrNull() ?: 0.0
        }

        fun parseLongMeta(json: String, key: String): Long {
            if (json.isBlank()) return 0L
            val prefix = "$key:"
            return json.split("|").firstOrNull { it.startsWith(prefix) }
                ?.removePrefix(prefix)?.toLongOrNull() ?: 0L
        }

        fun parseStringMeta(json: String, key: String): String {
            if (json.isBlank()) return ""
            val prefix = "$key:"
            return json.split("|").firstOrNull { it.startsWith(prefix) }
                ?.removePrefix(prefix).orEmpty()
        }

        fun parseBooleanMeta(json: String, key: String, defaultValue: Boolean): Boolean {
            if (json.isBlank()) return defaultValue
            val prefix = "$key:"
            val raw = json.split("|").firstOrNull { it.startsWith(prefix) }
                ?.removePrefix(prefix)?.trim()?.lowercase() ?: return defaultValue
            return when (raw) {
                "0", "false", "no", "inactivo" -> false
                "1", "true", "si", "activo" -> true
                else -> defaultValue
            }
        }

        fun toWeekCode(year: Long, weekOfYear: Long): Long =
            year * 100L + weekOfYear.coerceIn(1L, 53L)

        fun parseWeekKeyToCode(wKey: String): Long? {
            val parts = wKey.split("_")
            if (parts.size != 2) return null
            val y = parts[0].toLongOrNull() ?: return null
            val w = parts[1].toLongOrNull() ?: return null
            if (y !in 2001L..2100L || w !in 1L..53L) return null
            return toWeekCode(y, w)
        }

        fun previousWeek(year: Long, weekOfYear: Long): Pair<Long, Long> {
            val (monNoon, _) = PaymentPlan.computeWeekMondayToSaturdayNoonMillis(year, weekOfYear)
            val cal = Calendar.getInstance(Locale.US).apply {
                timeInMillis = monNoon
                add(Calendar.DAY_OF_YEAR, -7)
            }
            return LedgerTransaction.computeYearAndWeek(cal.timeInMillis)
        }

        fun nextWeek(year: Long, weekOfYear: Long): Pair<Long, Long> {
            val (monNoon, _) = PaymentPlan.computeWeekMondayToSaturdayNoonMillis(year, weekOfYear)
            val cal = Calendar.getInstance(Locale.US).apply {
                timeInMillis = monNoon
                add(Calendar.DAY_OF_YEAR, 7)
            }
            return LedgerTransaction.computeYearAndWeek(cal.timeInMillis)
        }

        fun isNextWeek(prevCode: Long, nextCode: Long): Boolean {
            if (prevCode <= 0L || nextCode <= 0L) return false
            val pY = prevCode / 100L
            val pW = prevCode % 100L
            if (pY !in 2001L..2100L || pW !in 1L..53L) return false
            val (nY, nW) = nextWeek(pY, pW)
            return toWeekCode(nY, nW) == nextCode
        }

        fun parseActivePeriods(json: String): List<EmployeeActivePeriod> {
            if (json.isBlank()) return emptyList()
            val prefix = "__ACTP:"
            val result = mutableListOf<EmployeeActivePeriod>()
            json.split("|").forEach { part ->
                if (part.startsWith(prefix)) {
                    val tokens = part.removePrefix(prefix).split("~")
                    if (tokens.size >= 2) {
                        val startCode = tokens[0].trim().toLongOrNull() ?: 0L
                        val rawEnd = tokens[1].trim().toLongOrNull() ?: 0L
                        if (startCode > 200000L) {
                            result.add(
                                EmployeeActivePeriod(
                                    startWeekCode = startCode,
                                    endWeekCode = rawEnd.takeIf { it > 200000L }
                                )
                            )
                        }
                    }
                }
            }
            return result.sortedBy { it.startWeekCode }
        }

        /**
         * Returns the employees belonging to a specific payroll week (year, weekOfYear):
         * those who were active during that week, OR already have an official receipt
         * or advance registered in that week.
         */
        fun employeesActiveInWeek(
            employees: List<EmployeeRecord>,
            year: Long,
            weekOfYear: Long,
            weekReceipts: List<PayrollRecord> = emptyList()
        ): List<EmployeeRecord> {
            return employees.filter { emp ->
                emp.isActiveInWeek(year, weekOfYear) ||
                    weekReceipts.any { rec ->
                        rec.employeeId == emp.id || rec.employeeName.equals(emp.name, ignoreCase = true)
                    } ||
                    emp.getAdvancesForWeek(year, weekOfYear).isNotEmpty()
            }
        }

        private fun normalizePosMatchKey(raw: String): String {
            return java.text.Normalizer.normalize(raw.trim().lowercase(Locale.ROOT), java.text.Normalizer.Form.NFD)
                .replace(Regex("\\p{InCombiningDiacriticalMarks}+"), "")
                .replace(Regex("^(?:pv:?\\s*|punto(?:\\s+de\\s+venta)?\\s+|la\\s+|el\\s+)"), "")
                .replace(Regex("\\s+"), " ")
                .trim()
        }

        /**
         * Finds the responsible employee ("encargado del punto") for a given Point of Sale name.
         * Priority:
         * 1. Active employee whose assignedPointOfSale matches [posName] (preferring one with WhatsApp).
         * 2. Any employee whose assignedPointOfSale matches [posName].
         * 3. Active employee whose name (or first name) matches [posName] (for POS named after seller).
         */
        fun findManagerForPointOfSale(
            posName: String,
            employees: List<EmployeeRecord>
        ): EmployeeRecord? {
            val targetKey = normalizePosMatchKey(posName)
            if (targetKey.isBlank() || employees.isEmpty()) return null

            fun EmployeeRecord.assignedPosKey(): String =
                normalizePosMatchKey(assignedPointOfSale.ifBlank { assignedPosName })

            fun EmployeeRecord.nameKey(): String = normalizePosMatchKey(name)
            fun EmployeeRecord.firstNameKey(): String = nameKey().substringBefore(" ")
            fun EmployeeRecord.hasWhatsApp(): Boolean = resolvedWhatsAppPhone().filter { it.isDigit() }.length >= 10

            // 1. Exact/normalized assigned POS match among active employees
            val activePosMatches = employees.filter { emp ->
                emp.isActive && emp.assignedPosKey().let { key ->
                    key.isNotBlank() && (key == targetKey || key.contains(targetKey) || targetKey.contains(key))
                }
            }
            if (activePosMatches.isNotEmpty()) {
                return activePosMatches.firstOrNull { it.assignedPosKey() == targetKey && it.hasWhatsApp() }
                    ?: activePosMatches.firstOrNull { it.assignedPosKey() == targetKey }
                    ?: activePosMatches.firstOrNull { it.hasWhatsApp() }
                    ?: activePosMatches.first()
            }

            // 2. Fallback: assigned POS match among any employees
            val anyPosMatches = employees.filter { emp ->
                emp.assignedPosKey().let { key ->
                    key.isNotBlank() && (key == targetKey || key.contains(targetKey) || targetKey.contains(key))
                }
            }
            if (anyPosMatches.isNotEmpty()) {
                return anyPosMatches.firstOrNull { it.hasWhatsApp() } ?: anyPosMatches.first()
            }

            // 3. Fallback: employee name matches POS name (e.g. "Josué", "Jaco")
            val activeNameMatches = employees.filter { emp ->
                emp.isActive && (emp.nameKey() == targetKey || emp.firstNameKey() == targetKey)
            }
            if (activeNameMatches.isNotEmpty()) {
                return activeNameMatches.firstOrNull { it.hasWhatsApp() } ?: activeNameMatches.first()
            }

            val anyNameMatches = employees.filter { emp ->
                emp.nameKey() == targetKey || emp.firstNameKey() == targetKey
            }
            return anyNameMatches.firstOrNull { it.hasWhatsApp() } ?: anyNameMatches.firstOrNull()
        }

        fun encodeAttendancePayload(
            attendance: Map<String, String>,
            weeklyAttendance: Map<String, Map<String, String>> = emptyMap(),
            advances: List<PayrollAdvanceItem> = emptyList(),
            bonuses: Double,
            deductions: Double,
            notes: String,
            hireDateMillis: Long,
            isActive: Boolean = true,
            activePeriods: List<EmployeeActivePeriod> = emptyList(),
            hasActivePeriodHistory: Boolean = activePeriods.isNotEmpty(),
            whatsappPhone: String = "",
            email: String = ""
        ): String {
            val parts = mutableListOf<String>()
            parts.add("__ACTIVE:${if (isActive) 1 else 0}")
            if (hasActivePeriodHistory || activePeriods.isNotEmpty()) {
                parts.add("__ACTP_TRACKED:1")
                activePeriods.sortedBy { it.startWeekCode }.takeLast(20).forEach { period ->
                    parts.add("__ACTP:${period.startWeekCode}~${period.endWeekCode ?: 0L}")
                }
            }
            attendance.forEach { (k, v) ->
                if (!k.startsWith("__") && (v == AttendanceDayState.PRESENT.name || v == AttendanceDayState.ABSENT.name)) {
                    parts.add("${k.replace("|", "").replace(":", "").trim()}:${v.replace("|", "").trim()}")
                }
            }
            // Keep the most recent 32 weeks of attendance history to stay well within 4000 chars
            weeklyAttendance.entries.toList().takeLast(32).forEach { entry ->
                val wKey = entry.key
                val dayMap = entry.value.filterValues {
                    it == AttendanceDayState.PRESENT.name || it == AttendanceDayState.ABSENT.name
                }
                if (wKey.isNotBlank() && dayMap.isNotEmpty()) {
                    val encodedDays = dayMap.entries.joinToString(",") { dayEntry ->
                        val d = dayEntry.key.replace("=", "").replace(",", "").trim()
                        val s = dayEntry.value.replace("=", "").replace(",", "").trim()
                        "$d=$s"
                    }
                    parts.add("__WEEK_${wKey.replace(":", "").replace("|", "").trim()}:$encodedDays")
                }
            }
            // Keep the most recent 40 payroll advances
            advances.takeLast(40).forEach { adv ->
                if (adv.amount > 0.0) {
                    val cleanId = adv.id.replace("|", "").replace("~", "").trim().ifBlank { "adv_${adv.dateMillis}" }
                    val cleanReason = adv.reason.replace("|", " ").replace("~", " ").trim().take(80)
                    parts.add("__ADV:$cleanId~${adv.dateMillis}~${adv.amount}~${adv.year}~${adv.weekOfYear}~$cleanReason")
                }
            }
            if (bonuses > 0.0) parts.add("__BONUSES:$bonuses")
            if (deductions > 0.0) parts.add("__DEDUCTIONS:$deductions")
            if (notes.isNotBlank()) parts.add("__NOTES:${notes.replace("|", " ").trim()}")
            if (hireDateMillis > 0L) parts.add("__HIRE:$hireDateMillis")
            val cleanWa = whatsappPhone.replace("|", "").replace(":", "").trim().take(40)
            if (cleanWa.isNotBlank()) parts.add("__WA:$cleanWa")
            val cleanEmail = email.replace("|", "").replace(":", "").trim().lowercase(Locale.ROOT).take(128)
            if (cleanEmail.isNotBlank()) parts.add("__EMAIL:$cleanEmail")
            return parts.joinToString("|").take(4000)
        }
    }
}

@Immutable
@IgnoreExtraProperties
data class PayrollRecord(
    @DocumentId val id: String = "",
    val userId: String = "",
    val employeeId: String = "",
    val employeeName: String = "",
    val employeeRole: String = "",
    val employeePhone: String = "",
    val periodLabel: String = "",
    val year: Long = 2026L,
    val weekOfYear: Long = 1L,
    val daysWorked: Double = 6.0,
    val basePay: Double = 0.0,
    val bonusAmount: Double = 0.0,
    val deductionAmount: Double = 0.0,
    val netAmount: Double = 0.0,
    val status: String = PaymentStatus.PAID.name,
    val notes: String = "",
    val paidAtMillis: Long = 0L,
    val periodStartMillis: Long = 0L,
    val periodEndMillis: Long = if (paidAtMillis > 0L) paidAtMillis else 0L,
    val bonuses: Double = bonusAmount,
    val deductions: Double = deductionAmount,
    val netPay: Double = netAmount,
    val paymentStatus: String = status,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun normalized(): PayrollRecord {
        val resolvedBonus = if (bonuses != 0.0) bonuses else bonusAmount
        val resolvedDeduction = if (deductions != 0.0) deductions else deductionAmount
        val resolvedNet = if (netPay != 0.0) netPay else netAmount
        val resolvedStatus = paymentStatus.ifBlank { status }.ifBlank { PaymentStatus.PAID.name }
        val resolvedEnd = if (periodEndMillis > 0L) periodEndMillis else paidAtMillis
        return copy(
            bonusAmount = resolvedBonus,
            bonuses = resolvedBonus,
            deductionAmount = resolvedDeduction,
            deductions = resolvedDeduction,
            netAmount = resolvedNet,
            netPay = resolvedNet,
            status = resolvedStatus,
            paymentStatus = resolvedStatus,
            periodEndMillis = resolvedEnd
        )
    }

    fun toCreateMap(authenticatedUserId: String): Map<String, Any> {
        val resolvedBonus = (if (bonuses != 0.0) bonuses else bonusAmount).coerceAtLeast(0.0)
        val resolvedDeduction = (if (deductions != 0.0) deductions else deductionAmount).coerceAtLeast(0.0)
        val resolvedNet = (if (netPay != 0.0) netPay else netAmount).coerceAtLeast(0.0)
        val resolvedStatus = if (paymentStatus == "PENDING" || status == "PENDING") "PENDING" else "PAID"
        val resolvedPaidMillis = paidAtMillis.takeIf { it > 0L } ?: periodEndMillis.coerceAtLeast(0L)
        val (computedYear, computedWeek) = if (year in 2001L..2100L && weekOfYear in 1L..53L) {
            year to weekOfYear
        } else if (resolvedPaidMillis > 0L) {
            LedgerTransaction.computeYearAndWeek(resolvedPaidMillis)
        } else {
            year to weekOfYear
        }
        return mapOf(
            "userId" to authenticatedUserId,
            "employeeId" to employeeId.trim().ifBlank { "emp_general" }.take(128),
            "employeeName" to employeeName.trim().ifBlank { "Empleado" }.take(120),
            "employeeRole" to employeeRole.trim().take(100),
            "employeePhone" to employeePhone.trim().take(40),
            "periodLabel" to periodLabel.trim().ifBlank { "Semana $computedWeek • $computedYear" }.take(120),
            "year" to computedYear.coerceIn(1970L, 2100L),
            "weekOfYear" to computedWeek.coerceIn(1L, 54L),
            "daysWorked" to daysWorked.coerceIn(0.0, 31.0),
            "basePay" to basePay.coerceAtLeast(0.0),
            "bonusAmount" to resolvedBonus,
            "deductionAmount" to resolvedDeduction,
            "netAmount" to resolvedNet,
            "status" to resolvedStatus,
            "notes" to notes.trim().take(500),
            "paidAtMillis" to resolvedPaidMillis,
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp()
        )
    }

    fun toUpdateMap(): Map<String, Any> {
        val resolvedBonus = (if (bonuses != 0.0) bonuses else bonusAmount).coerceAtLeast(0.0)
        val resolvedDeduction = (if (deductions != 0.0) deductions else deductionAmount).coerceAtLeast(0.0)
        val resolvedNet = (if (netPay != 0.0) netPay else netAmount).coerceAtLeast(0.0)
        val resolvedStatus = if (paymentStatus == "PENDING" || status == "PENDING") "PENDING" else "PAID"
        val resolvedPaidMillis = paidAtMillis.takeIf { it > 0L } ?: periodEndMillis.coerceAtLeast(0L)
        val (computedYear, computedWeek) = if (year in 2001L..2100L && weekOfYear in 1L..53L) {
            year to weekOfYear
        } else if (resolvedPaidMillis > 0L) {
            LedgerTransaction.computeYearAndWeek(resolvedPaidMillis)
        } else {
            year to weekOfYear
        }
        return mapOf(
            "employeeName" to employeeName.trim().ifBlank { "Empleado" }.take(120),
            "employeeRole" to employeeRole.trim().take(100),
            "employeePhone" to employeePhone.trim().take(40),
            "periodLabel" to periodLabel.trim().ifBlank { "Semana $computedWeek • $computedYear" }.take(120),
            "year" to computedYear.coerceIn(1970L, 2100L),
            "weekOfYear" to computedWeek.coerceIn(1L, 54L),
            "daysWorked" to daysWorked.coerceIn(0.0, 31.0),
            "basePay" to basePay.coerceAtLeast(0.0),
            "bonusAmount" to resolvedBonus,
            "deductionAmount" to resolvedDeduction,
            "netAmount" to resolvedNet,
            "status" to resolvedStatus,
            "notes" to notes.trim().take(500),
            "paidAtMillis" to resolvedPaidMillis,
            "updatedAt" to FieldValue.serverTimestamp()
        )
    }
}

/**
 * Represents a user-configured non-working calendar day ("día inhábil sin ingresos")
 * excluded when calculating Payment Plan daily savings targets.
 * Stored in Firestore at `/users/{userId}/payment_non_working_days/{dateKey}`.
 */
@Keep
@Immutable
@IgnoreExtraProperties
data class PaymentNonWorkingDay(
    @DocumentId val id: String = "",
    val userId: String = "",
    val dateKey: String = "",
    val dateMillis: Long = 0L,
    val note: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun toCreateMap(overrideUserId: String = userId): Map<String, Any> {
        val cleanKey = dateKey.trim().ifBlank { id.trim() }
        val resolvedMillis = dateMillis.takeIf { it > 0L }
            ?: PaymentPlan.parseDateKeyToLocalNoonMillis(cleanKey)
            ?: PaymentPlan.normalizeCalendarDateMillis(System.currentTimeMillis())
        return mapOf(
            "userId" to overrideUserId.ifBlank { userId },
            "dateKey" to cleanKey,
            "dateMillis" to resolvedMillis,
            "note" to note.trim().take(120),
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp()
        )
    }

    fun toUpdateMap(): Map<String, Any> {
        val cleanKey = dateKey.trim().ifBlank { id.trim() }
        val resolvedMillis = dateMillis.takeIf { it > 0L }
            ?: PaymentPlan.parseDateKeyToLocalNoonMillis(cleanKey)
            ?: PaymentPlan.normalizeCalendarDateMillis(System.currentTimeMillis())
        return mapOf(
            "dateMillis" to resolvedMillis,
            "note" to note.trim().take(120),
            "updatedAt" to FieldValue.serverTimestamp()
        )
    }

    companion object {
        private val DATE_KEY_REGEX = Regex("^[0-9]{4}-[0-9]{2}-[0-9]{2}$")

        fun isValidDateKey(raw: String): Boolean = DATE_KEY_REGEX.matches(raw.trim())
    }
}



