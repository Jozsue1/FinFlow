package com.example.assistant

import android.content.Context
import android.provider.Settings
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONArray
import org.json.JSONObject
import java.text.Normalizer
import java.util.Locale
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap

data class WhatsAppConnectionConfig(
    val businessPhoneNumber: String = DEFAULT_BUSINESS_PHONE,
    val personalSenderPhoneNumber: String = DEFAULT_PERSONAL_SENDER_PHONE,
    val personalSenderContactName: String = DEFAULT_PERSONAL_SENDER_NAME,
    val autoProcessNotifications: Boolean = true,
    val restrictToSenderNumber: Boolean = true,
    val defaultPosSellingPrice: Double = 15.0,
    val defaultProductUnitPrice: Double = 45.0
) {
    fun isSingleIdentifierAuthorized(rawIdentifier: String): Boolean {
        val trimmed = rawIdentifier.trim()
        if (trimmed.isBlank()) return false

        // 1. Check 10-digit phone number match (e.g. +525655236577 -> 5655236577)
        val expectedDigits = normalizeDigitsLast10(personalSenderPhoneNumber)
        val candidateDigits = normalizeDigitsLast10(trimmed)
        if (expectedDigits.length == 10 && candidateDigits.length == 10 && candidateDigits == expectedDigits) {
            return true
        }

        // 2. Check contact name match (e.g. "Josué Silva" -> "josue silva")
        val candidateName = normalizeSenderName(trimmed)
        val expectedName = normalizeSenderName(
            personalSenderContactName.ifBlank { DEFAULT_PERSONAL_SENDER_NAME }
        )
        if (candidateName.isNotBlank() && expectedName.isNotBlank() && candidateName == expectedName) {
            return true
        }

        return false
    }

    fun isAuthorizedSender(chatTitle: String, messageSender: String? = null): Boolean {
        if (!restrictToSenderNumber) return true

        val titleTrimmed = chatTitle.trim()
        val senderTrimmed = messageSender?.trim().orEmpty()
        val titleAuthorized = isSingleIdentifierAuthorized(titleTrimmed)
        val isGenericAppTitle = normalizeSenderName(titleTrimmed).let {
            it.isBlank() || it == "whatsapp" || it == "whatsapp business"
        }

        return if (senderTrimmed.isNotBlank()) {
            val senderAuthorized = isSingleIdentifierAuthorized(senderTrimmed)
            senderAuthorized && (isGenericAppTitle || titleAuthorized)
        } else {
            titleAuthorized
        }
    }

    companion object {
        const val DEFAULT_BUSINESS_PHONE = "+528713850126"
        const val DEFAULT_PERSONAL_SENDER_PHONE = "+525655236577"
        const val DEFAULT_PERSONAL_SENDER_NAME = "Josué Silva"

        fun formatPhoneDisplay(raw: String): String {
            val digits = raw.filter { it.isDigit() }
            return when {
                digits.length == 12 && digits.startsWith("52") -> {
                    "+52 ${digits.substring(2, 5)} ${digits.substring(5, 8)} ${digits.substring(8, 12)}"
                }
                digits.length == 13 && digits.startsWith("521") -> {
                    "+52 ${digits.substring(3, 6)} ${digits.substring(6, 9)} ${digits.substring(9, 13)}"
                }
                digits.length == 10 -> {
                    "+52 ${digits.substring(0, 3)} ${digits.substring(3, 6)} ${digits.substring(6, 10)}"
                }
                else -> raw.trim().ifBlank { DEFAULT_BUSINESS_PHONE }
            }
        }

        fun normalizeDigitsLast10(raw: String): String {
            val digits = raw.filter { it.isDigit() }
            return if (digits.length >= 10) digits.takeLast(10) else digits
        }

        fun normalizeSenderName(raw: String): String {
            val withoutCountSuffix = raw.trim()
                .replace(Regex("""\(\d+\s*[^)]*\)$"""), "")
                .trim()
            return Normalizer.normalize(withoutCountSuffix, Normalizer.Form.NFD)
                .replace(Regex("\\p{Mn}+"), "")
                .lowercase(Locale.ROOT)
                .replace(Regex("[^a-z0-9\\s]"), " ")
                .replace(Regex("\\s+"), " ")
                .trim()
        }
    }
}

/**
 * Represents a referenceable data parameter that the user can insert when programming
 * custom WhatsApp rules and expected responses.
 */
data class AssistantPromptElement(
    val token: String,
    val label: String,
    val exampleValue: String,
    val description: String,
    val category: String = "General"
)

/**
 * Represents a quick-insertable logical instruction block for building Advanced Functions
 * without updating the APK.
 */
data class AssistantActionBlock(
    val title: String,
    val instructionText: String,
    val description: String
)

/**
 * Represents an AutoResponder.ai-style rule mapping incoming messages and all configured
 * trigger variations (`triggerVariations`) to an action and dynamic response with parameters.
 * Includes both rules built via AI Studio and rules created via Gemini AI or manually.
 */
data class CustomAssistantPrompt(
    val id: String = UUID.randomUUID().toString(),
    val title: String = "",
    val triggerExample: String,
    val triggerVariations: List<String> = emptyList(),
    val matchMode: String = MATCH_SMART,
    val expectedResponseTemplate: String,
    val actionType: String = ACTION_QUERY_OR_INSTRUCTION,
    val actionDescription: String = "",
    val defaultCategory: String = "",
    val defaultConcept: String = "",
    val defaultPaymentStatus: String = "PENDING",
    val createdByGemini: Boolean = false,
    val ruleSource: String = if (createdByGemini) SOURCE_GEMINI_AI else SOURCE_AI_STUDIO,
    val enabled: Boolean = true
) {
    /**
     * Returns the primary trigger phrase along with all configured trigger variations,
     * deduplicated (case-insensitive) and trimmed.
     */
    fun allTriggerPatterns(): List<String> {
        val combined = mutableListOf<String>()
        val seenLower = mutableSetOf<String>()
        for (item in (listOf(triggerExample) + triggerVariations)) {
            val clean = item.trim()
            if (clean.isNotBlank() && seenLower.add(clean.lowercase(Locale.ROOT))) {
                combined.add(clean)
            }
        }
        return combined
    }

    fun displayTitle(): String {
        if (title.isNotBlank()) return title
        if (actionDescription.isNotBlank()) return actionDescription
        return when (actionType) {
            ACTION_CREATE_EXPENSE -> "Registrar Gasto (${defaultConcept.ifBlank { "Dinámico" }})"
            ACTION_CREATE_INCOME -> "Registrar Venta / Ingreso (${defaultConcept.ifBlank { "Punto de Venta" }})"
            ACTION_POS_SETTLEMENT -> "Liquidación de Punto de Venta"
            ACTION_UPDATE_STATUS_PAID -> "Marcar Gasto como Pagado"
            ACTION_UPDATE_DAY_RECORD_AMOUNT -> "Modificar Monto de Registro del Día"
            ACTION_UPDATE_PRODUCT_PRICE -> "Actualizar Precio de Insumo"
            ACTION_CONVERSATIONAL_EXPENSE_CYCLE -> "Ciclo Interactivo de Gastos"
            ACTION_CREATE_PAYMENT_PLAN -> "Crear Nuevo Plan de Pago"
            ACTION_ADD_PLAN_CONTRIBUTION -> "Aportación a Plan de Pago"
            ACTION_BATCH_POS_SALES_OK -> "Ventas por Puntos con 'OK' (Todo Vendido)"
            ACTION_BULK_SALES_IMPORT -> "Migración Masiva de Ventas Confirmadas ($)"
            ACTION_EMPLOYEE_ATTENDANCE -> "Control de Asistencia de Empleados"
            else -> "Consulta / Función Automática"
        }
    }

    fun toJson(): JSONObject = JSONObject().apply {
        put("id", id)
        put("title", title)
        put("triggerExample", triggerExample)
        val variationsArray = JSONArray()
        triggerVariations.forEach { if (it.isNotBlank()) variationsArray.put(it.trim()) }
        put("triggerVariations", variationsArray)
        put("matchMode", matchMode)
        put("expectedResponseTemplate", expectedResponseTemplate)
        put("actionType", actionType)
        put("actionDescription", actionDescription)
        put("defaultCategory", defaultCategory)
        put("defaultConcept", defaultConcept)
        put("defaultPaymentStatus", defaultPaymentStatus)
        put("createdByGemini", createdByGemini)
        put("ruleSource", ruleSource)
        put("enabled", enabled)
    }

    companion object {
        const val ACTION_QUERY_OR_INSTRUCTION = "QUERY_OR_INSTRUCTION"
        const val ACTION_QUERY = ACTION_QUERY_OR_INSTRUCTION
        const val ACTION_CREATE_EXPENSE = "CREATE_EXPENSE"
        const val ACTION_CREATE_INCOME = "CREATE_INCOME"
        const val ACTION_POS_SETTLEMENT = "POS_SETTLEMENT"
        const val ACTION_UPDATE_STATUS_PAID = "UPDATE_STATUS_PAID"
        const val ACTION_UPDATE_DAY_RECORD_AMOUNT = "UPDATE_DAY_RECORD_AMOUNT"
        const val ACTION_UPDATE_PRODUCT_PRICE = "UPDATE_PRODUCT_PRICE"
        const val ACTION_CONVERSATIONAL_EXPENSE_CYCLE = "CONVERSATIONAL_EXPENSE_CYCLE"
        const val ACTION_CREATE_PAYMENT_PLAN = "CREATE_PAYMENT_PLAN"
        const val ACTION_ADD_PLAN_CONTRIBUTION = "ADD_PLAN_CONTRIBUTION"
        const val ACTION_BATCH_POS_SALES_OK = "BATCH_POS_SALES_OK"
        const val ACTION_BULK_SALES_IMPORT = "BULK_SALES_IMPORT"
        const val ACTION_EMPLOYEE_ATTENDANCE = "EMPLOYEE_ATTENDANCE"

        const val MATCH_SMART = "SMART"
        const val MATCH_CONTAINS = "CONTAINS"
        const val MATCH_EXACT = "EXACT"

        const val SOURCE_AI_STUDIO = "AI_STUDIO"
        const val SOURCE_GEMINI_AI = "GEMINI_AI"
        const val SOURCE_MANUAL = "MANUAL"

        fun fromJson(obj: JSONObject): CustomAssistantPrompt {
            val variations = mutableListOf<String>()
            val arr = obj.optJSONArray("triggerVariations")
            if (arr != null) {
                for (i in 0 until arr.length()) {
                    val v = arr.optString(i).trim()
                    if (v.isNotBlank()) variations.add(v)
                }
            }
            val createdByGemini = obj.optBoolean("createdByGemini", false)
            val id = obj.optString("id", UUID.randomUUID().toString())
            val defaultSource = when {
                createdByGemini -> SOURCE_GEMINI_AI
                id.startsWith("default_") || id.startsWith("aistudio_") -> SOURCE_AI_STUDIO
                else -> SOURCE_MANUAL
            }
            return CustomAssistantPrompt(
                id = id,
                title = obj.optString("title", ""),
                triggerExample = obj.optString("triggerExample", ""),
                triggerVariations = variations,
                matchMode = obj.optString("matchMode", MATCH_SMART),
                expectedResponseTemplate = obj.optString("expectedResponseTemplate", ""),
                actionType = obj.optString("actionType", ACTION_QUERY_OR_INSTRUCTION),
                actionDescription = obj.optString("actionDescription", ""),
                defaultCategory = obj.optString("defaultCategory", ""),
                defaultConcept = obj.optString("defaultConcept", ""),
                defaultPaymentStatus = obj.optString("defaultPaymentStatus", "PENDING"),
                createdByGemini = createdByGemini,
                ruleSource = obj.optString("ruleSource", defaultSource),
                enabled = obj.optBoolean("enabled", true)
            )
        }
    }
}

/**
 * Represents a message inside the Gemini AI Rule Builder chat.
 */
data class GeminiBuilderChatMessage(
    val id: String = UUID.randomUUID().toString(),
    val isFromUser: Boolean,
    val text: String,
    val timestampMillis: Long = System.currentTimeMillis(),
    val generatedPrompt: CustomAssistantPrompt? = null,
    val isError: Boolean = false
) {
    fun toJson(): JSONObject = JSONObject().apply {
        put("id", id)
        put("isFromUser", isFromUser)
        put("text", text)
        put("timestampMillis", timestampMillis)
        put("isError", isError)
        if (generatedPrompt != null) {
            put("generatedPrompt", generatedPrompt.toJson())
        }
    }

    companion object {
        fun fromJson(obj: JSONObject): GeminiBuilderChatMessage {
            val promptObj = obj.optJSONObject("generatedPrompt")
            return GeminiBuilderChatMessage(
                id = obj.optString("id", UUID.randomUUID().toString()),
                isFromUser = obj.optBoolean("isFromUser", false),
                text = obj.optString("text", ""),
                timestampMillis = obj.optLong("timestampMillis", System.currentTimeMillis()),
                generatedPrompt = promptObj?.let { CustomAssistantPrompt.fromJson(it) },
                isError = obj.optBoolean("isError", false)
            )
        }
    }
}

data class AssistantChatMessage(
    val id: String = UUID.randomUUID().toString(),
    val senderPhone: String = WhatsAppConnectionConfig.DEFAULT_PERSONAL_SENDER_PHONE,
    val senderName: String = "",
    val isFromUser: Boolean,
    val text: String,
    val timestampMillis: Long = System.currentTimeMillis(),
    val actionBadges: List<String> = emptyList(),
    val isError: Boolean = false
) {
    fun toJson(): JSONObject = JSONObject().apply {
        put("id", id)
        put("senderPhone", senderPhone)
        put("senderName", senderName)
        put("isFromUser", isFromUser)
        put("text", text)
        put("timestampMillis", timestampMillis)
        put("isError", isError)
        val badgeArr = JSONArray()
        actionBadges.forEach { badgeArr.put(it) }
        put("actionBadges", badgeArr)
    }

    companion object {
        fun fromJson(obj: JSONObject): AssistantChatMessage {
            val badges = mutableListOf<String>()
            val arr = obj.optJSONArray("actionBadges")
            if (arr != null) {
                for (i in 0 until arr.length()) {
                    val item = arr.optString(i)
                    if (item.isNotBlank()) badges.add(item)
                }
            }
            return AssistantChatMessage(
                id = obj.optString("id", UUID.randomUUID().toString()),
                senderPhone = obj.optString("senderPhone", WhatsAppConnectionConfig.DEFAULT_PERSONAL_SENDER_PHONE),
                senderName = obj.optString("senderName", ""),
                isFromUser = obj.optBoolean("isFromUser", false),
                text = obj.optString("text", ""),
                timestampMillis = obj.optLong("timestampMillis", System.currentTimeMillis()),
                actionBadges = badges,
                isError = obj.optBoolean("isError", false)
            )
        }
    }
}

typealias WhatsAppAssistantMessage = AssistantChatMessage

data class CommandExecutionResult(
    val replyText: String,
    val actionBadges: List<String> = emptyList(),
    val isError: Boolean = false
)

/**
 * Temporary conversational memory when the user sends a "Nuevo plan de pago" command
 * with missing required fields.
 */
data class PendingPaymentPlanDraft(
    val name: String? = null,
    val isRecurring: Boolean? = null,
    val frequency: String? = null, // "WEEKLY", "BIWEEKLY", "MONTHLY", "NONE"
    val totalInstallments: Int? = null,
    val paymentAmount: Double? = null,
    val dueDateMillis: Long? = null,
    val startDateMillis: Long = System.currentTimeMillis(),
    val updatedAtMillis: Long = System.currentTimeMillis()
) {
    fun toJson(): JSONObject = JSONObject().apply {
        put("name", name.orEmpty())
        if (isRecurring != null) put("isRecurring", isRecurring)
        put("frequency", frequency.orEmpty())
        if (totalInstallments != null) put("totalInstallments", totalInstallments)
        if (paymentAmount != null) put("paymentAmount", paymentAmount)
        if (dueDateMillis != null) put("dueDateMillis", dueDateMillis)
        put("startDateMillis", startDateMillis)
        put("updatedAtMillis", updatedAtMillis)
    }

    companion object {
        fun fromJson(obj: JSONObject): PendingPaymentPlanDraft {
            return PendingPaymentPlanDraft(
                name = obj.optString("name", "").takeIf { it.isNotBlank() },
                isRecurring = if (obj.has("isRecurring")) obj.optBoolean("isRecurring") else null,
                frequency = obj.optString("frequency", "").takeIf { it.isNotBlank() },
                totalInstallments = if (obj.has("totalInstallments")) obj.optInt("totalInstallments").takeIf { it > 0 } else null,
                paymentAmount = if (obj.has("paymentAmount")) obj.optDouble("paymentAmount").takeIf { it > 0.0 } else null,
                dueDateMillis = if (obj.has("dueDateMillis")) obj.optLong("dueDateMillis").takeIf { it > 0L } else null,
                startDateMillis = obj.optLong("startDateMillis", System.currentTimeMillis()),
                updatedAtMillis = obj.optLong("updatedAtMillis", System.currentTimeMillis())
            )
        }
    }
}

/**
 * An item awaiting confirmation/payment status in an active conversational rule cycle.
 */
data class PendingRuleItem(
    val rawText: String,
    val concept: String,
    val quantity: Double? = null,
    val unit: String? = null,
    val unitPrice: Double? = null,
    val calculatedAmount: Double,
    val isExplicitCurrency: Boolean = false,
    val defaultCategory: String = "Inversión",
    val note: String = "",
    val hasAssignedCategory: Boolean = true
) {
    fun toJson(): JSONObject = JSONObject().apply {
        put("rawText", rawText)
        put("concept", concept)
        if (quantity != null) put("quantity", quantity)
        put("unit", unit.orEmpty())
        if (unitPrice != null) put("unitPrice", unitPrice)
        put("calculatedAmount", calculatedAmount)
        put("isExplicitCurrency", isExplicitCurrency)
        put("defaultCategory", defaultCategory)
        put("note", note)
        put("hasAssignedCategory", hasAssignedCategory)
    }

    companion object {
        fun fromJson(obj: JSONObject): PendingRuleItem {
            return PendingRuleItem(
                rawText = obj.optString("rawText", ""),
                concept = obj.optString("concept", ""),
                quantity = if (obj.has("quantity")) obj.optDouble("quantity") else null,
                unit = obj.optString("unit", "").takeIf { it.isNotBlank() },
                unitPrice = if (obj.has("unitPrice")) obj.optDouble("unitPrice") else null,
                calculatedAmount = obj.optDouble("calculatedAmount", 0.0),
                isExplicitCurrency = obj.optBoolean("isExplicitCurrency", false),
                defaultCategory = obj.optString("defaultCategory", "Inversión"),
                note = obj.optString("note", ""),
                hasAssignedCategory = obj.optBoolean("hasAssignedCategory", true)
            )
        }
    }
}

/**
 * Temporary conversational session when a rule initiates an interactive cycle.
 * While this cycle is active, all other rules are paused until the user answers (or cancels).
 */
data class ActiveRuleCycle(
    val id: String = UUID.randomUUID().toString(),
    val promptId: String? = null,
    val originalUserMessage: String,
    val targetDateMillis: Long,
    val pendingItems: List<PendingRuleItem>,
    val questionAsked: String,
    val cycleMode: String = MODE_PAYMENT_STATUS,
    val createdAtMillis: Long = System.currentTimeMillis()
) {
    fun isExpired(nowMillis: Long = System.currentTimeMillis()): Boolean {
        return nowMillis - createdAtMillis > 15 * 60 * 1000L // 15 min expiry
    }

    fun toJson(): JSONObject = JSONObject().apply {
        put("id", id)
        put("promptId", promptId.orEmpty())
        put("originalUserMessage", originalUserMessage)
        put("targetDateMillis", targetDateMillis)
        val itemsArr = JSONArray()
        pendingItems.forEach { itemsArr.put(it.toJson()) }
        put("pendingItems", itemsArr)
        put("questionAsked", questionAsked)
        put("cycleMode", cycleMode)
        put("createdAtMillis", createdAtMillis)
    }

    companion object {
        const val MODE_PAYMENT_STATUS = "PAYMENT_STATUS"
        const val MODE_ASSIGN_CATEGORY = "ASSIGN_CATEGORY"

        fun fromJson(obj: JSONObject): ActiveRuleCycle {
            val items = mutableListOf<PendingRuleItem>()
            val arr = obj.optJSONArray("pendingItems")
            if (arr != null) {
                for (i in 0 until arr.length()) {
                    val itemObj = arr.optJSONObject(i)
                    if (itemObj != null) items.add(PendingRuleItem.fromJson(itemObj))
                }
            }
            return ActiveRuleCycle(
                id = obj.optString("id", UUID.randomUUID().toString()),
                promptId = obj.optString("promptId", "").takeIf { it.isNotBlank() },
                originalUserMessage = obj.optString("originalUserMessage", ""),
                targetDateMillis = obj.optLong("targetDateMillis", System.currentTimeMillis()),
                pendingItems = items,
                questionAsked = obj.optString("questionAsked", ""),
                cycleMode = obj.optString("cycleMode", MODE_PAYMENT_STATUS),
                createdAtMillis = obj.optLong("createdAtMillis", System.currentTimeMillis())
            )
        }
    }
}

object WhatsAppAssistantStorage {
    private const val PREFS_NAME = "whatsapp_assistant_prefs"
    private const val KEY_BUSINESS_PHONE = "business_phone"
    private const val KEY_PERSONAL_PHONE = "personal_phone"
    private const val KEY_PERSONAL_SENDER_NAME = "personal_sender_contact_name"
    private const val KEY_AUTO_NOTIFICATIONS = "auto_notifications"
    private const val KEY_RESTRICT_SENDER_V2 = "restrict_to_sender_v2"
    private const val KEY_DEFAULT_POS_PRICE = "default_pos_price"
    private const val KEY_DEFAULT_PRODUCT_PRICE = "default_product_price"
    private const val KEY_MESSAGES_PREFIX = "messages_"
    private const val KEY_GEMINI_BUILDER_MESSAGES_PREFIX = "gemini_builder_messages_"
    private const val KEY_CUSTOM_PROMPTS_PREFIX = "custom_prompts_"
    private const val KEY_DELETED_DEFAULT_IDS_PREFIX = "deleted_default_ids_"
    private const val KEY_PENDING_PLAN_DRAFT_PREFIX = "pending_plan_draft_"
    private const val KEY_ACTIVE_RULE_CYCLE_PREFIX = "active_rule_cycle_"
    private const val KEY_LAST_NOTIFICATION_STATUS = "last_notification_status"

    private val inMemoryCustomPrompts = ConcurrentHashMap<String, List<CustomAssistantPrompt>>()
    private val inMemoryMessages = ConcurrentHashMap<String, List<AssistantChatMessage>>()
    private val inMemoryGeminiMessages = ConcurrentHashMap<String, List<GeminiBuilderChatMessage>>()
    private val inMemoryPendingPlanDrafts = ConcurrentHashMap<String, PendingPaymentPlanDraft>()
    private val inMemoryActiveRuleCycles = ConcurrentHashMap<String, ActiveRuleCycle>()
    @Volatile
    private var inMemoryConfig: WhatsAppConnectionConfig? = null

    private val _updatesFlow = MutableStateFlow(0L)
    val updatesFlow: StateFlow<Long> = _updatesFlow.asStateFlow()

    fun notifyUpdated() {
        _updatesFlow.value = System.currentTimeMillis()
    }

    fun loadActiveRuleCycle(userId: String, context: Context? = null): ActiveRuleCycle? {
        inMemoryActiveRuleCycles[userId]?.let { return it }
        if (context != null) {
            try {
                val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                val raw = prefs.getString("$KEY_ACTIVE_RULE_CYCLE_PREFIX$userId", null)
                if (!raw.isNullOrBlank()) {
                    val cycle = ActiveRuleCycle.fromJson(JSONObject(raw))
                    inMemoryActiveRuleCycles[userId] = cycle
                    return cycle
                }
            } catch (_: Exception) {
            }
        }
        return null
    }

    fun saveActiveRuleCycle(
        userId: String,
        cycle: ActiveRuleCycle,
        context: Context? = null
    ) {
        inMemoryActiveRuleCycles[userId] = cycle
        if (context != null) {
            try {
                val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                prefs.edit().putString("$KEY_ACTIVE_RULE_CYCLE_PREFIX$userId", cycle.toJson().toString()).apply()
            } catch (_: Exception) {
            }
        }
        notifyUpdated()
    }

    fun clearActiveRuleCycle(userId: String, context: Context? = null) {
        inMemoryActiveRuleCycles.remove(userId)
        if (context != null) {
            try {
                val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                prefs.edit().remove("$KEY_ACTIVE_RULE_CYCLE_PREFIX$userId").apply()
            } catch (_: Exception) {
            }
        }
        notifyUpdated()
    }

    fun loadPendingPlanDraft(userId: String, context: Context? = null): PendingPaymentPlanDraft? {
        inMemoryPendingPlanDrafts[userId]?.let { return it }
        if (context != null) {
            try {
                val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                val raw = prefs.getString("$KEY_PENDING_PLAN_DRAFT_PREFIX$userId", null)
                if (!raw.isNullOrBlank()) {
                    val draft = PendingPaymentPlanDraft.fromJson(JSONObject(raw))
                    inMemoryPendingPlanDrafts[userId] = draft
                    return draft
                }
            } catch (_: Exception) {
            }
        }
        return null
    }

    fun savePendingPlanDraft(
        userId: String,
        draft: PendingPaymentPlanDraft,
        context: Context? = null
    ) {
        inMemoryPendingPlanDrafts[userId] = draft
        if (context != null) {
            try {
                val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                prefs.edit().putString("$KEY_PENDING_PLAN_DRAFT_PREFIX$userId", draft.toJson().toString()).apply()
            } catch (_: Exception) {
            }
        }
        notifyUpdated()
    }

    fun clearPendingPlanDraft(userId: String, context: Context? = null) {
        inMemoryPendingPlanDrafts.remove(userId)
        if (context != null) {
            try {
                val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                prefs.edit().remove("$KEY_PENDING_PLAN_DRAFT_PREFIX$userId").apply()
            } catch (_: Exception) {
            }
        }
        notifyUpdated()
    }

    /**
     * Quick logical building blocks for creating Advanced Functions without APK updates.
     */
    val availableActionBlocks: List<AssistantActionBlock> = listOf(
        AssistantActionBlock(
            title = "➕ Sumar gastos de esta semana + detalle",
            instructionText = "Suma el total de los gastos de este concepto de esta semana y muestra el detalle.",
            description = "Calcula la suma semanal y desglosa cada registro con fecha, monto y estatus"
        ),
        AssistantActionBlock(
            title = "📊 Sumar gastos del mes + detalle",
            instructionText = "Suma el total de los gastos de este concepto de este mes y muestra el detalle.",
            description = "Calcula el acumulado mensual y muestra la lista detallada"
        ),
        AssistantActionBlock(
            title = "💰 Ventas y balance de hoy",
            instructionText = "📊 Hoy llevas {{total_sales_today}} en ventas ({{gorditas_sold_today}}), {{total_expenses_today}} en gastos y un balance neto de {{net_balance_today}}.",
            description = "Muestra ventas de hoy, piezas vendidas, gastos y utilidad neta"
        ),
        AssistantActionBlock(
            title = "📦 Confirmación de gasto registrado",
            instructionText = "✅ Registrado: {{concepto}} por {{monto}} ({{estatus}}) en {{categoria}} • Total gastos hoy: {{total_expenses_today}}",
            description = "Confirma el gasto guardado e incluye el acumulado del día"
        ),
        AssistantActionBlock(
            title = "🔄 Ciclo interactivo (preguntar qué se pagó)",
            instructionText = "¿Pagaste alguna de estas cosas?",
            description = "Pausa las demás reglas, pregunta qué pagaste y guarda con fecha y estatus"
        ),
        AssistantActionBlock(
            title = "⏳ Listar pagos pendientes de hoy",
            instructionText = "📋 Pagos sin pagar de hoy ({{pending_count_today}}):\n{{pending_list_today}}\n• Total pendiente hoy: {{pending_expenses_today}}",
            description = "Lista todos los gastos con estatus Pendiente del día"
        ),
        AssistantActionBlock(
            title = "🧾 Resumen diario completo",
            instructionText = "📊 *Resumen Diario ({{fecha}})*:\n• Ventas de hoy: {{total_ventas_hoy}}\n• Gastos de hoy: {{total_gastos_hoy}}\n• Aportaciones a planes: {{total_aportaciones_hoy}}\n• Balance de hoy: {{balance_hoy}}",
            description = "Corte diario con ventas, gastos, abonos del día a planes de pago y balance neto"
        ),
        AssistantActionBlock(
            title = "📋 Ventas por puntos con fecha y 'OK'",
            instructionText = "✅ *Ventas registradas ({{fecha}})*:\n{{detalle_puntos_venta}}\n• Total vendido: {{total_ventas_reportadas}}",
            description = "Registra múltiples puntos con fecha, calcula gorditas × precio unitario con 'ok' y previene duplicados"
        ),
        AssistantActionBlock(
            title = "📥 Importar ventas masivas por fecha y monto ($)",
            instructionText = "✅ *Importación de ventas completada* ({{cantidad_registros_importados}} registros en {{fechas_importadas}}):\n{{resumen_importacion_ventas}}\n• *Total general registrado: {{total_ventas_reportadas}}*\n• Estado: *Completado*",
            description = "Migra ventas confirmadas de múltiples fechas con montos directos (ej. '7 octubre / colona $988 / josue $913') como Completado"
        ),
        AssistantActionBlock(
            title = "⚖️ Balance de ventas vs gastos de la semana",
            instructionText = "📊 Resumen semanal:\n• Ventas: {{total_sales_week}}\n• Gastos: {{total_expenses_week}}\n• Balance neto: {{net_balance_week}}",
            description = "Compara ingresos y egresos semanales y calcula la utilidad"
        )
    )

    /**
     * Referenceable dynamic data parameters (English & Spanish tokens) shown to the user
     * when configuring rules and responses.
     */
    val availablePromptElements: List<AssistantPromptElement> = listOf(
        // Ventas / Sales
        AssistantPromptElement(
            token = "{{total_sales_today}}",
            label = "Total Sales Today",
            exampleValue = "$1,680.00",
            description = "Suma total de ventas registradas hoy (también {{total_ventas_hoy}})",
            category = "Ventas"
        ),
        AssistantPromptElement(
            token = "{{total_ventas_hoy}}",
            label = "Total Ventas Hoy",
            exampleValue = "$1,680.00",
            description = "Suma total de ingresos por ventas de hoy",
            category = "Ventas"
        ),
        AssistantPromptElement(
            token = "{{total_sales_yesterday}}",
            label = "Ventas de Ayer",
            exampleValue = "$1,420.00",
            description = "Suma total de ventas registradas ayer ({{total_ventas_ayer}})",
            category = "Ventas"
        ),
        AssistantPromptElement(
            token = "{{total_sales_week}}",
            label = "Ventas de la Semana",
            exampleValue = "$8,450.00",
            description = "Suma total de ventas de esta semana ({{total_ventas_semana}})",
            category = "Ventas"
        ),
        AssistantPromptElement(
            token = "{{total_sales_month}}",
            label = "Ventas del Mes",
            exampleValue = "$34,200.00",
            description = "Suma total de ventas de este mes ({{total_ventas_mes}})",
            category = "Ventas"
        ),
        AssistantPromptElement(
            token = "{{gorditas_sold_today}}",
            label = "Piezas Vendidas Hoy",
            exampleValue = "112 piezas",
            description = "Total de gorditas/piezas vendidas hoy ({{piezas_vendidas_hoy}})",
            category = "Ventas"
        ),
        AssistantPromptElement(
            token = "{{gorditas_sold_week}}",
            label = "Piezas Semana",
            exampleValue = "580 piezas",
            description = "Total de gorditas/piezas vendidas esta semana ({{piezas_vendidas_semana}})",
            category = "Ventas"
        ),
        AssistantPromptElement(
            token = "{{punto_venta}}",
            label = "Punto de Venta",
            exampleValue = "Colonia",
            description = "Nombre del punto de venta ({{pos_name}})",
            category = "Ventas"
        ),
        AssistantPromptElement(
            token = "{{piezas_hoy_punto}}",
            label = "Piezas Hoy (PV)",
            exampleValue = "64 piezas",
            description = "Piezas enviadas o vendidas hoy en ese punto ({{pos_pieces_today}})",
            category = "Ventas"
        ),
        AssistantPromptElement(
            token = "{{venta_hoy_punto}}",
            label = "Venta Hoy (PV)",
            exampleValue = "$960.00",
            description = "Monto de venta de hoy en ese punto ({{pos_sales_today}})",
            category = "Ventas"
        ),
        AssistantPromptElement(
            token = "{{detalle_puntos_venta}}",
            label = "Detalle Puntos Venta",
            exampleValue = "• Josue: 64 pzas × $15.00 = $960.00 (Todo vendido OK)\n• Jaco: 49 pzas × $15.00 = $735.00 (Todo vendido OK)",
            description = "Desglose por punto con piezas, precio y cálculo total ({{detalle_ventas}})",
            category = "Ventas"
        ),
        AssistantPromptElement(
            token = "{{total_ventas_reportadas}}",
            label = "Total Ventas Reportadas",
            exampleValue = "$2,655.00",
            description = "Suma monetaria total de las ventas reportadas en el lote",
            category = "Ventas"
        ),
        AssistantPromptElement(
            token = "{{total_piezas_reportadas}}",
            label = "Total Piezas Reportadas",
            exampleValue = "177 piezas",
            description = "Suma total de piezas reportadas en el mensaje",
            category = "Ventas"
        ),
        AssistantPromptElement(
            token = "{{resumen_importacion_ventas}}",
            label = "Resumen Importación Ventas",
            exampleValue = "📅 7 de octubre ($3,122.00):\n• Colonia: $988.00 (Completado)\n• Josue: $913.00 (Completado)",
            description = "Desglose por fechas y puntos de venta de todas las ventas importadas",
            category = "Ventas"
        ),
        AssistantPromptElement(
            token = "{{cantidad_registros_importados}}",
            label = "Registros Importados",
            exampleValue = "8",
            description = "Cantidad total de registros de venta confirmados guardados en la importación",
            category = "Ventas"
        ),
        AssistantPromptElement(
            token = "{{fechas_importadas}}",
            label = "Fechas Procesadas",
            exampleValue = "2 fechas",
            description = "Número de fechas distintas procesadas en el mensaje de importación",
            category = "Ventas"
        ),

        // Gastos / Expenses
        AssistantPromptElement(
            token = "{{total_expenses_today}}",
            label = "Total Gastos Hoy",
            exampleValue = "$420.00",
            description = "Suma total de gastos registrados hoy ({{total_gastos_hoy}})",
            category = "Gastos"
        ),
        AssistantPromptElement(
            token = "{{total_gastos_hoy}}",
            label = "Total Gastos Hoy (ES)",
            exampleValue = "$420.00",
            description = "Suma total de gastos registrados hoy",
            category = "Gastos"
        ),
        AssistantPromptElement(
            token = "{{total_expenses_yesterday}}",
            label = "Gastos de Ayer",
            exampleValue = "$510.00",
            description = "Suma total de gastos de ayer ({{total_gastos_ayer}})",
            category = "Gastos"
        ),
        AssistantPromptElement(
            token = "{{total_expenses_week}}",
            label = "Total Gastos Semana",
            exampleValue = "$3,120.00",
            description = "Suma total de gastos de toda esta semana ({{total_gastos_semana}})",
            category = "Gastos"
        ),
        AssistantPromptElement(
            token = "{{total_expenses_month}}",
            label = "Total Gastos Mes",
            exampleValue = "$12,480.00",
            description = "Suma total de gastos de este mes ({{total_gastos_mes}})",
            category = "Gastos"
        ),
        AssistantPromptElement(
            token = "{{paid_expenses_today}}",
            label = "Gastos Pagados Hoy",
            exampleValue = "$300.00",
            description = "Total de gastos ya pagados hoy ({{gastos_pagados_hoy}})",
            category = "Gastos"
        ),
        AssistantPromptElement(
            token = "{{pending_expenses_today}}",
            label = "Total Sin Pagar Hoy",
            exampleValue = "$177.50",
            description = "Suma de gastos pendientes de hoy ({{total_pendiente_hoy}})",
            category = "Gastos"
        ),
        AssistantPromptElement(
            token = "{{lista_pendientes_hoy}}",
            label = "Lista Sin Pagar Hoy",
            exampleValue = "• Manteca (1.5 kg): $67.50\n• Queso (1 kg): $110.00",
            description = "Lista detallada de gastos pendientes hoy ({{pending_list_today}})",
            category = "Gastos"
        ),
        AssistantPromptElement(
            token = "{{cantidad_pendientes_hoy}}",
            label = "Nº Pendientes Hoy",
            exampleValue = "2",
            description = "Número de registros pendientes hoy ({{pending_count_today}})",
            category = "Gastos"
        ),
        AssistantPromptElement(
            token = "{{total_pendiente_todos}}",
            label = "Total Pendientes Acumulados",
            exampleValue = "$267.50",
            description = "Suma de todos los gastos pendientes ({{all_pending_total}})",
            category = "Gastos"
        ),
        AssistantPromptElement(
            token = "{{lista_pendientes_todos}}",
            label = "Lista Todos los Pendientes",
            exampleValue = "• Manteca: $67.50\n• Prensado: $200.00",
            description = "Lista de todos los gastos sin pagar ({{all_pending_list}})",
            category = "Gastos"
        ),

        // Registro / Parámetros del Comando
        AssistantPromptElement(
            token = "{{concepto}}",
            label = "Concepto / Producto",
            exampleValue = "Manteca",
            description = "Nombre del insumo o gasto detectado ({{item}} / {{producto}})",
            category = "Registro"
        ),
        AssistantPromptElement(
            token = "{{producto}}",
            label = "Producto",
            exampleValue = "manteca",
            description = "Nombre del producto o insumo consultado",
            category = "Registro"
        ),
        AssistantPromptElement(
            token = "{{monto}}",
            label = "Monto ($)",
            exampleValue = "$300.00",
            description = "Monto del registro o cálculo actual ({{amount}})",
            category = "Registro"
        ),
        AssistantPromptElement(
            token = "{{cantidad}}",
            label = "Cantidad y Unidad",
            exampleValue = "2 kg",
            description = "Cantidad detectada en el mensaje ({{quantity}})",
            category = "Registro"
        ),
        AssistantPromptElement(
            token = "{{precio_unitario}}",
            label = "Precio Unitario",
            exampleValue = "$45.00",
            description = "Precio por unidad del producto ({{unit_price}})",
            category = "Registro"
        ),
        AssistantPromptElement(
            token = "{{estatus}}",
            label = "Estatus de Pago",
            exampleValue = "Pagado",
            description = "Estatus del gasto: Pagado o Pendiente ({{status}})",
            category = "Registro"
        ),
        AssistantPromptElement(
            token = "{{categoria}}",
            label = "Categoría",
            exampleValue = "Inversión",
            description = "Categoría asignada al registro ({{category}})",
            category = "Registro"
        ),
        AssistantPromptElement(
            token = "{{fecha}}",
            label = "Fecha del Registro",
            exampleValue = "1 Nov",
            description = "Fecha aplicada al movimiento ({{date}})",
            category = "Registro"
        ),
        AssistantPromptElement(
            token = "{{total_semana}}",
            label = "Total Semana (Concepto)",
            exampleValue = "$650.00",
            description = "Suma semanal de ese concepto específico ({{total_week_concept}})",
            category = "Registro"
        ),
        AssistantPromptElement(
            token = "{{detalle_semana}}",
            label = "Detalle Semana (Concepto)",
            exampleValue = "• Lun: $350.00 (Pagado)\n• Jue: $300.00 (Pendiente)",
            description = "Desglose semanal de ese concepto ({{detail_week_concept}})",
            category = "Registro"
        ),
        AssistantPromptElement(
            token = "{{cantidad_registros_semana}}",
            label = "Nº Registros Semana",
            exampleValue = "2",
            description = "Veces que se registró ese concepto en la semana",
            category = "Registro"
        ),
        AssistantPromptElement(
            token = "{{ultima_fecha}}",
            label = "Última Fecha Compra",
            exampleValue = "19 Jul",
            description = "Fecha del último registro de ese producto ({{last_purchase_date}})",
            category = "Registro"
        ),
        AssistantPromptElement(
            token = "{{ultima_cantidad}}",
            label = "Última Cantidad",
            exampleValue = "1 bulto",
            description = "Cantidad comprada la última vez ({{last_purchase_quantity}})",
            category = "Registro"
        ),
        AssistantPromptElement(
            token = "{{ultimo_monto}}",
            label = "Último Monto",
            exampleValue = "$350.00",
            description = "Monto pagado la última vez ({{last_purchase_amount}})",
            category = "Registro"
        ),
        AssistantPromptElement(
            token = "{{ultimo_estatus}}",
            label = "Último Estatus",
            exampleValue = "Pagado",
            description = "Estatus del último registro ({{last_purchase_status}})",
            category = "Registro"
        ),

        // Balance, Cuentas y Planes
        AssistantPromptElement(
            token = "{{balance_hoy}}",
            label = "Balance de Hoy",
            exampleValue = "$1,260.00",
            description = "Balance neto del día (Ventas de hoy menos gastos de hoy) ({{net_balance_today}})",
            category = "Balance y Planes"
        ),
        AssistantPromptElement(
            token = "{{total_aportaciones_hoy}}",
            label = "Total Aportaciones Hoy",
            exampleValue = "$350.00",
            description = "Total abonado hoy a planes de pago ({{aportaciones_pagadas_hoy}} / {{today_contributions_paid}})",
            category = "Balance y Planes"
        ),
        AssistantPromptElement(
            token = "{{net_balance_today}}",
            label = "Balance Neto Hoy",
            exampleValue = "$1,260.00",
            description = "Ventas de hoy menos gastos de hoy ({{balance_hoy}})",
            category = "Balance y Planes"
        ),
        AssistantPromptElement(
            token = "{{net_balance_week}}",
            label = "Balance Neto Semana",
            exampleValue = "$5,330.00",
            description = "Ventas de la semana menos gastos de la semana ({{balance_semana}})",
            category = "Balance y Planes"
        ),
        AssistantPromptElement(
            token = "{{available_cash}}",
            label = "Saldo Disponible Cuentas",
            exampleValue = "$4,850.00",
            description = "Total disponible en cuentas de efectivo/banco ({{saldo_disponible}})",
            category = "Balance y Planes"
        ),
        AssistantPromptElement(
            token = "{{today_contributions_due}}",
            label = "Aportación Sugerida Hoy",
            exampleValue = "$350.00",
            description = "Total sugerido a aportar hoy en Planes de Pago ({{aportacion_sugerida_hoy}})",
            category = "Balance y Planes"
        ),
        AssistantPromptElement(
            token = "{{today_contributions_paid}}",
            label = "Aportado Hoy a Planes",
            exampleValue = "$200.00",
            description = "Total ya abonado hoy a Planes de Pago ({{aportacion_pagada_hoy}})",
            category = "Balance y Planes"
        ),
        AssistantPromptElement(
            token = "{{active_plans_count}}",
            label = "Planes de Pago Activos",
            exampleValue = "4",
            description = "Número de planes de pago activos ({{planes_activos}})",
            category = "Balance y Planes"
        )
    )

    /**
     * Complete catalog of built-in AI Studio rules AND default Gemini AI rules so the
     * "Reglas" section displays every existing rule in the system and lets the user
     * customize parameters and trigger variations for all of them.
     */
    private val DEPRECATED_CONFLICTING_RULE_IDS = setOf(
        "default_bulk_sales_import",
        "default_pos_dispatch",
        "default_pos_settlement",
        "default_interactive_expense_cycle"
    )

    private val inMemoryProductCategories = mutableMapOf<String, MutableMap<String, String>>()

    fun saveProductCategoryAssignment(
        userId: String,
        productName: String,
        category: String,
        context: Context? = null
    ) {
        val normKey = Normalizer.normalize(productName.trim(), Normalizer.Form.NFD)
            .replace(Regex("\\p{Mn}+"), "")
            .lowercase(Locale.ROOT)
        if (normKey.isBlank() || category.isBlank()) return
        val userMap = inMemoryProductCategories.getOrPut(userId) { mutableMapOf() }
        userMap[normKey] = category.trim()
        if (context != null) {
            try {
                val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                val obj = JSONObject()
                userMap.forEach { (k, v) -> obj.put(k, v) }
                prefs.edit().putString("product_categories_$userId", obj.toString()).apply()
            } catch (_: Exception) {
            }
        }
    }

    fun getAssignedProductCategory(
        userId: String,
        productName: String,
        context: Context? = null
    ): String? {
        val normKey = Normalizer.normalize(productName.trim(), Normalizer.Form.NFD)
            .replace(Regex("\\p{Mn}+"), "")
            .lowercase(Locale.ROOT)
        if (normKey.isBlank()) return null
        val cached = inMemoryProductCategories[userId]?.get(normKey)
        if (cached != null) return cached
        if (context != null) {
            try {
                val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                val raw = prefs.getString("product_categories_$userId", null)
                if (!raw.isNullOrBlank()) {
                    val obj = JSONObject(raw)
                    val map = inMemoryProductCategories.getOrPut(userId) { mutableMapOf() }
                    val keys = obj.keys()
                    while (keys.hasNext()) {
                        val k = keys.next()
                        map[k] = obj.optString(k, "")
                    }
                    return map[normKey]?.takeIf { it.isNotBlank() }
                }
            } catch (_: Exception) {
            }
        }
        return null
    }

    /**
     * Complete catalog of built-in AI Studio rules AND default Gemini AI rules so the
     * "Reglas" section displays every existing rule in the system and lets the user
     * customize parameters and trigger variations for all of them.
     */
    fun defaultCustomPrompts(): List<CustomAssistantPrompt> = listOf(
        // 1. INGRESOS — Por puntos de venta día actual
        CustomAssistantPrompt(
            id = "default_pos_sales_today",
            title = "Ingresos por Puntos de Venta (Día Actual)",
            triggerExample = "Jaco 64, Colonia 64, Jacobo 48, Jaco 48",
            triggerVariations = listOf(
                "Jaco 64 Colonia 64 Jacobo 48 Jaco 48",
                "Jaco llevo 64",
                "Colonia 64",
                "Jacobo 48",
                "Josue 64"
            ),
            matchMode = CustomAssistantPrompt.MATCH_SMART,
            expectedResponseTemplate = "✅ Ingresos por ventas creados\n{{fecha}}\n{{detalle_puntos_venta}}",
            actionType = CustomAssistantPrompt.ACTION_CREATE_INCOME,
            actionDescription = "Crea el registro de ingreso por punto de venta (1 o más registros) en la fecha actual multiplicando la cantidad de gorditas por el precio del punto con estado ⏳ por confirmar",
            defaultCategory = "Venta",
            defaultConcept = "{{punto_venta}}",
            defaultPaymentStatus = "PENDING",
            createdByGemini = false,
            ruleSource = CustomAssistantPrompt.SOURCE_AI_STUDIO,
            enabled = true
        ),
        // 2. INGRESOS — Por puntos de venta fecha específica
        CustomAssistantPrompt(
            id = "default_pos_sales_date",
            title = "Ingresos por Puntos de Venta (Fecha Específica)",
            triggerExample = "01 nov: Jaco 64, Colonia 64, Jacobo 48, Jaco 48",
            triggerVariations = listOf(
                "01 nov: Jaco 64 Colonia 64 Jacobo 48 Jaco 48",
                "Lunes: Jaco 64, Colonia 64, Jacobo 48, Jaco 48",
                "Martes: Jaco 64 Colonia 64 Jacobo 48 Jaco 48",
                "Jaco llevo 64 el Lunes",
                "4 septiempre: Jaco 64, Colonia 64",
                "4 de semptiembre: Jaco 64"
            ),
            matchMode = CustomAssistantPrompt.MATCH_SMART,
            expectedResponseTemplate = "✅ Ingresos por ventas creados\n{{fecha}}\n{{detalle_puntos_venta}}",
            actionType = CustomAssistantPrompt.ACTION_CREATE_INCOME,
            actionDescription = "Crea 1 o más registros de ingreso por punto de venta en el día de la semana o fecha anterior indicada con estado ⏳ por confirmar",
            defaultCategory = "Venta",
            defaultConcept = "{{punto_venta}}",
            defaultPaymentStatus = "PENDING",
            createdByGemini = false,
            ruleSource = CustomAssistantPrompt.SOURCE_AI_STUDIO,
            enabled = true
        ),
        // 3. INGRESOS — Actualización de cantidad, montos y estados en Colonia
        CustomAssistantPrompt(
            id = "default_pos_settlement_colonia",
            title = "Actualización y Confirmación de Venta en Punto Colonia",
            triggerExample = "En la colonia se vendio todo, se fue en taxi",
            triggerVariations = listOf(
                "Colina ok, pago taxi",
                "En la colonia se vendio todo, pago taxi",
                "En la colonia quedaron 4, se fue en taxi",
                "En la colonia quedaron 4, pago taxi",
                "Colonia ok, pago taxi",
                "En la colonia se vendio todo",
                "En la colonia quedaron 4"
            ),
            matchMode = CustomAssistantPrompt.MATCH_SMART,
            expectedResponseTemplate = "✅ Ingreso por venta confirmado:\n- *Colonia* {{piezas_hoy_punto}} vendidas, *{{venta_hoy_punto}}*",
            actionType = CustomAssistantPrompt.ACTION_POS_SETTLEMENT,
            actionDescription = "Resta 1 pieza de almuerzo de la encargada (y sobrantes si quedaron), descuenta $25 de taxi creando el gasto en Transporte (Pagado) y confirma la venta de Colonia",
            defaultCategory = "Venta",
            defaultConcept = "Colonia",
            defaultPaymentStatus = "PAID",
            createdByGemini = false,
            ruleSource = CustomAssistantPrompt.SOURCE_AI_STUDIO,
            enabled = true
        ),
        // 4. INGRESOS — Actualización de cantidad, montos y estados en todos los otros puntos
        CustomAssistantPrompt(
            id = "default_pos_settlement_other",
            title = "Actualización y Confirmación en Otros Puntos (Jaco, Josue, Jacobo)",
            triggerExample = "Jaco vendio todo",
            triggerVariations = listOf(
                "Josue vendio todo",
                "Jacobo vendio todo",
                "Jaco ok",
                "Josue ok",
                "Jacobo ok",
                "A Jaco le quedaron 4",
                "A Josue le quedaron 4",
                "A Jacobo le quedaron 4",
                "Le quedaron 4 a Jaco",
                "Le quedaron 4 a Josue",
                "Le quedaron 4 a Jacobo"
            ),
            matchMode = CustomAssistantPrompt.MATCH_SMART,
            expectedResponseTemplate = "✅ Ingreso por venta confirmado:\n- *{{punto_venta}}* {{piezas_hoy_punto}} vendidas, *{{venta_hoy_punto}}*",
            actionType = CustomAssistantPrompt.ACTION_POS_SETTLEMENT,
            actionDescription = "Calcula piezas vendidas × precio del punto (restando sobrantes si se indican, sin restar almuerzo) y actualiza el ingreso a Confirmado",
            defaultCategory = "Venta",
            defaultConcept = "{{punto_venta}}",
            defaultPaymentStatus = "PAID",
            createdByGemini = false,
            ruleSource = CustomAssistantPrompt.SOURCE_AI_STUDIO,
            enabled = true
        ),
        // 5. GASTOS — Registro de inversiones (Pendiente por defecto + verificación de categoría)
        CustomAssistantPrompt(
            id = "default_expense_investments",
            title = "Registro de Inversiones y Gastos (Pendiente por Defecto)",
            triggerExample = "Anota 4 de leche, 2 de manteca y 350 de prensado",
            triggerVariations = listOf(
                "Anota 300 de prensado",
                "300 de prensado",
                "anota del martes 4 de leche, 2 de manteca y 350 de prensado",
                "del lunes 4 de leche y 2 de manteca",
                "4 de leche, 2 de manteca y 350 de prensado",
                "4 sept: 4 de leche y 300 de prensado"
            ),
            matchMode = CustomAssistantPrompt.MATCH_SMART,
            expectedResponseTemplate = "✅ *Gastos de inversión registrados (Pendiente)* • Fecha: {{fecha}}",
            actionType = CustomAssistantPrompt.ACTION_CREATE_EXPENSE,
            actionDescription = "Registra 1 o más gastos de inversión con estado Pendiente en la fecha actual o indicada; si un producto no está guardado ni tiene categoría, solicita su categoría",
            defaultCategory = "Inversión",
            defaultConcept = "{{concepto}}",
            defaultPaymentStatus = "PENDING",
            createdByGemini = false,
            ruleSource = CustomAssistantPrompt.SOURCE_AI_STUDIO,
            enabled = true
        ),
        // 6. GASTOS — Actualizar estado de inversiones a Pagado
        CustomAssistantPrompt(
            id = "default_mark_paid",
            title = "Actualizar Estado de Inversiones a Pagado",
            triggerExample = "pague la leche",
            triggerVariations = listOf(
                "ya pague el queso",
                "marca como pagado el prensado",
                "pague toda la inversion de hoy",
                "pague toda la inversion",
                "pague la manteca y el queso de hoy",
                "ya pague el prensado",
                "pague la manteca",
                "liquide el queso de ayer",
                "marcar pagado prensado"
            ),
            matchMode = CustomAssistantPrompt.MATCH_SMART,
            expectedResponseTemplate = "✅ *Estatus actualizado a Pagado:* {{concepto}} ({{fecha}}) • Pendiente hoy: {{pending_expenses_today}}",
            actionType = CustomAssistantPrompt.ACTION_UPDATE_STATUS_PAID,
            actionDescription = "Modifica el registro del día actual y marca como Pagado el gasto del producto mencionado o toda la inversión del día",
            defaultCategory = "Inversión",
            defaultConcept = "{{concepto}}",
            defaultPaymentStatus = "PAID",
            createdByGemini = false,
            ruleSource = CustomAssistantPrompt.SOURCE_AI_STUDIO,
            enabled = true
        ),
        // 7. APORTACIONES A PLAN DE PAGOS — Registro de aportaciones a cuentas
        CustomAssistantPrompt(
            id = "default_plan_contribution",
            title = "Registro de Aportaciones a Cuentas (Plan de Pagos)",
            triggerExample = "Aparte 500 para la pitarra",
            triggerVariations = listOf(
                "aparte 1000 para la colegiatura",
                "aporte 100 para nomina",
                "Aporte $500 a la pitarra y $500 a Ramon",
                "cuanto tengo que aportar hoy?",
                "cuanto tego que aportar hoy",
                "abone $300 a la pitarra",
                "aporte 200 a Ramon"
            ),
            matchMode = CustomAssistantPrompt.MATCH_SMART,
            expectedResponseTemplate = "✅ Aportación aplicada • Sugerido restante hoy: {{today_contributions_due}} (Abonado hoy: {{today_contributions_paid}})",
            actionType = CustomAssistantPrompt.ACTION_ADD_PLAN_CONTRIBUTION,
            actionDescription = "Busca la cuenta en planes de pagos por similitud de nombre (ej. pitarra, colegiatura, nómina) y registra la aportación",
            defaultCategory = "Plan de Pagos",
            defaultConcept = "Plan de Pago",
            defaultPaymentStatus = "PAID",
            createdByGemini = false,
            ruleSource = CustomAssistantPrompt.SOURCE_AI_STUDIO,
            enabled = true
        ),
        // Reglas complementarias que no entran en conflicto (consultas, resúmenes, edición de precio/monto)
        CustomAssistantPrompt(
            id = "default_expense_variations",
            title = "Registrar Gasto Pagado Directo (Bilingüe / Variaciones)",
            triggerExample = "pague $300 de manteca",
            triggerVariations = listOf(
                "$300 de manteca (pagado)",
                "manteca 300 pagado",
                "paid $300 for butter",
                "$300 for butter (paid)",
                "butter 300 paid"
            ),
            matchMode = CustomAssistantPrompt.MATCH_SMART,
            expectedResponseTemplate = "✅ *Gasto registrado:* {{concepto}} por *{{monto}}* ({{estatus}}) en *{{categoria}}* • Fecha: {{fecha}}",
            actionType = CustomAssistantPrompt.ACTION_CREATE_EXPENSE,
            actionDescription = "Registra un gasto cuando se indica explícitamente que ya fue pagado en el mismo mensaje",
            defaultCategory = "Inversión",
            defaultConcept = "{{concepto}}",
            defaultPaymentStatus = "PAID",
            createdByGemini = false,
            ruleSource = CustomAssistantPrompt.SOURCE_AI_STUDIO,
            enabled = true
        ),
        CustomAssistantPrompt(
            id = "default_edit_day_record",
            title = "Modificar Monto y Estatus de Gasto del Día",
            triggerExample = "el prensado cambio a $200 y ya lo pague",
            triggerVariations = listOf(
                "el prensado cambio a $200",
                "la manteca cambio a $180 y ya la pague",
                "cambio el queso a $220 pagado"
            ),
            matchMode = CustomAssistantPrompt.MATCH_SMART,
            expectedResponseTemplate = "✅ *Registro actualizado:* {{concepto}} ahora es *{{monto}}* ({{estatus}})",
            actionType = CustomAssistantPrompt.ACTION_UPDATE_DAY_RECORD_AMOUNT,
            actionDescription = "Modifica el importe de un gasto registrado hoy y opcionalmente lo marca como Pagado en el mismo paso",
            defaultCategory = "Operación",
            defaultConcept = "{{concepto}}",
            defaultPaymentStatus = "PAID",
            createdByGemini = false,
            ruleSource = CustomAssistantPrompt.SOURCE_AI_STUDIO,
            enabled = true
        ),
        CustomAssistantPrompt(
            id = "default_update_product_price",
            title = "Actualizar Precio Unitario de Insumo en Catálogo",
            triggerExample = "El prensado ahora cuesta $280",
            triggerVariations = listOf(
                "el precio de la manteca ahora es $48",
                "la leche ahora cuesta $29",
                "el maiz subio a $390"
            ),
            matchMode = CustomAssistantPrompt.MATCH_SMART,
            expectedResponseTemplate = "✅ *Precio base actualizado:* {{concepto}} ahora cuesta *{{monto}}* en tu catálogo de insumos.",
            actionType = CustomAssistantPrompt.ACTION_UPDATE_PRODUCT_PRICE,
            actionDescription = "Actualiza el precio por unidad (kg, litro, bulto) en la base de datos para futuros cálculos",
            defaultCategory = "Inversión",
            defaultConcept = "{{concepto}}",
            defaultPaymentStatus = "PAID",
            createdByGemini = false,
            ruleSource = CustomAssistantPrompt.SOURCE_AI_STUDIO,
            enabled = true
        ),
        CustomAssistantPrompt(
            id = "default_sales_today",
            title = "Consultar Ventas y Balance de Hoy",
            triggerExample = "cuanto llevamos de ventas hoy?",
            triggerVariations = listOf(
                "ventas de hoy",
                "cuanto vendimos hoy",
                "total sales today",
                "balance de hoy"
            ),
            matchMode = CustomAssistantPrompt.MATCH_SMART,
            expectedResponseTemplate = "📊 Hoy llevas {{total_sales_today}} en ventas registradas y {{total_expenses_today}} en gastos (Balance neto: {{net_balance_today}}).",
            actionType = CustomAssistantPrompt.ACTION_QUERY_OR_INSTRUCTION,
            actionDescription = "Consulta el total de ingresos por ventas de hoy, gastos del día y utilidad neta",
            defaultCategory = "Venta",
            defaultConcept = "Ventas de hoy",
            defaultPaymentStatus = "PAID",
            createdByGemini = false,
            ruleSource = CustomAssistantPrompt.SOURCE_AI_STUDIO,
            enabled = true
        ),
        CustomAssistantPrompt(
            id = "default_weekly_gasolina",
            title = "Sumar Gastos de la Semana por Concepto",
            triggerExample = "cuanto gaste en gasolina esta semana",
            triggerVariations = listOf(
                "gastos de gasolina esta semana",
                "cuanto gaste en manteca esta semana",
                "cuanto gaste en prensado esta semana",
                "total de gasolina esta semana"
            ),
            matchMode = CustomAssistantPrompt.MATCH_SMART,
            expectedResponseTemplate = "Suma el total de los gastos de gasolina de esta semana y muestra el detalle.",
            actionType = CustomAssistantPrompt.ACTION_QUERY_OR_INSTRUCTION,
            actionDescription = "Suma los gastos semanales del concepto consultado y desglosa cada movimiento con fecha y estatus",
            defaultCategory = "Operación",
            defaultConcept = "{{producto}}",
            defaultPaymentStatus = "PENDING",
            createdByGemini = false,
            ruleSource = CustomAssistantPrompt.SOURCE_AI_STUDIO,
            enabled = true
        ),
        CustomAssistantPrompt(
            id = "default_unpaid_today",
            title = "Consultar Pagos y Gastos Pendientes de Hoy",
            triggerExample = "que pagos tengo sin pagar hoy",
            triggerVariations = listOf(
                "¿qué gastos tengo pendientes por pagar hoy?",
                "pendientes de hoy",
                "que debo hoy",
                "cuentas sin pagar hoy"
            ),
            matchMode = CustomAssistantPrompt.MATCH_SMART,
            expectedResponseTemplate = "📋 Pagos sin pagar de hoy ({{cantidad_pendientes_hoy}}):\n{{lista_pendientes_hoy}}\n• Total pendiente hoy: {{total_pendiente_hoy}}",
            actionType = CustomAssistantPrompt.ACTION_QUERY_OR_INSTRUCTION,
            actionDescription = "Lista todos los gastos con estatus Pendiente registrados hoy y su suma total",
            defaultCategory = "Inversión",
            defaultConcept = "Pendientes hoy",
            defaultPaymentStatus = "PENDING",
            createdByGemini = false,
            ruleSource = CustomAssistantPrompt.SOURCE_AI_STUDIO,
            enabled = true
        ),
        CustomAssistantPrompt(
            id = "default_last_purchase",
            title = "Consultar Última Compra de Producto",
            triggerExample = "cuando fue la ultima vez que compre maiz?",
            triggerVariations = listOf(
                "ultima compra de maiz",
                "cuando compre manteca por ultima vez",
                "fecha de la ultima compra de queso"
            ),
            matchMode = CustomAssistantPrompt.MATCH_SMART,
            expectedResponseTemplate = "La última vez que compraste {{producto}} fue el {{ultima_fecha}} y compraste {{ultima_cantidad}}.",
            actionType = CustomAssistantPrompt.ACTION_QUERY_OR_INSTRUCTION,
            actionDescription = "Busca la fecha, cantidad y monto de la compra más reciente del insumo indicado",
            defaultCategory = "Inversión",
            defaultConcept = "{{producto}}",
            defaultPaymentStatus = "PAID",
            createdByGemini = false,
            ruleSource = CustomAssistantPrompt.SOURCE_AI_STUDIO,
            enabled = true
        ),
        CustomAssistantPrompt(
            id = "default_weekly_summary_ticket",
            title = "Resumen Semanal / Ticket de Corte",
            triggerExample = "Resumen semanal",
            triggerVariations = listOf(
                "corte de caja semanal",
                "ticket semanal",
                "resumen de la semana"
            ),
            matchMode = CustomAssistantPrompt.MATCH_SMART,
            expectedResponseTemplate = "📊 Resumen semanal:\n• Ventas: {{total_sales_week}}\n• Gastos: {{total_expenses_week}}\n• Balance neto: {{net_balance_week}}",
            actionType = CustomAssistantPrompt.ACTION_QUERY_OR_INSTRUCTION,
            actionDescription = "Genera el ticket completo de la semana con ingresos por PV, gastos pagados/pendientes, planes y utilidad neta",
            defaultCategory = "Resumen",
            defaultConcept = "Corte semanal",
            defaultPaymentStatus = "PAID",
            createdByGemini = false,
            ruleSource = CustomAssistantPrompt.SOURCE_AI_STUDIO,
            enabled = true
        ),
        CustomAssistantPrompt(
            id = "default_daily_summary_ticket",
            title = "Resumen Diario / Corte de Caja de Hoy",
            triggerExample = "Resumen diario",
            triggerVariations = listOf(
                "resumen de hoy",
                "corte de hoy",
                "corte diario",
                "resumen del dia",
                "corte del dia",
                "corte de caja de hoy",
                "ticket diario",
                "corte de caja diario"
            ),
            matchMode = CustomAssistantPrompt.MATCH_SMART,
            expectedResponseTemplate = "📊 *Resumen Diario ({{fecha}})*:\n• Ventas de hoy: {{total_ventas_hoy}}\n• Gastos de hoy: {{total_gastos_hoy}}\n• Aportaciones a planes: {{total_aportaciones_hoy}}\n• Balance de hoy: {{balance_hoy}}",
            actionType = CustomAssistantPrompt.ACTION_QUERY_OR_INSTRUCTION,
            actionDescription = "Genera el corte o resumen del día con ventas, gastos, aportaciones abonadas a planes y balance neto",
            defaultCategory = "Resumen",
            defaultConcept = "Corte diario",
            defaultPaymentStatus = "PAID",
            createdByGemini = false,
            ruleSource = CustomAssistantPrompt.SOURCE_AI_STUDIO,
            enabled = true
        ),
        CustomAssistantPrompt(
            id = "default_batch_pos_sales_ok",
            title = "Ventas por Puntos con Fecha y 'OK' (Todo Vendido)",
            triggerExample = "sábado 3 de octubre\njosue 64 ok\ncolonia 64 ok\njaco 49 ok",
            triggerVariations = listOf(
                "josue 64 ok\ncolonia 64 ok\njaco 49 ok",
                "viernes 2 de octubre\njosue 50 ok\ncolonia 60 ok",
                "3 de octubre\ncolonia 64 ok\njaco 49 ok",
                "josue 64 ok, colonia 64 ok, jaco 49 ok"
            ),
            matchMode = CustomAssistantPrompt.MATCH_SMART,
            expectedResponseTemplate = "✅ *Ventas registradas ({{fecha}})*:\n{{detalle_puntos_venta}}\n• Total vendido: {{total_ventas_reportadas}}",
            actionType = CustomAssistantPrompt.ACTION_BATCH_POS_SALES_OK,
            actionDescription = "Registra las ventas en la fecha indicada calculando piezas × precio unitario para cada punto con 'ok' (todo vendido) y previene duplicados con otras reglas",
            defaultCategory = "Venta",
            defaultConcept = "Ventas por punto",
            defaultPaymentStatus = "PAID",
            createdByGemini = false,
            ruleSource = CustomAssistantPrompt.SOURCE_AI_STUDIO,
            enabled = true
        ),
        CustomAssistantPrompt(
            id = "default_attendance_today_complete",
            title = "Asistencia de Empleados: Completa Hoy",
            triggerExample = "Asistencia de hoy: completa",
            triggerVariations = listOf(
                "asistencia de hoy completa",
                "asistencia hoy: completa",
                "asistencia completa",
                "asistencia de hoy: todos"
            ),
            matchMode = CustomAssistantPrompt.MATCH_SMART,
            expectedResponseTemplate = "✅ *Asistencia de hoy registrada: Completa*\n{{detalle_asistencia}}",
            actionType = CustomAssistantPrompt.ACTION_EMPLOYEE_ATTENDANCE,
            actionDescription = "Asigna asistencia (Asistió) en el día de hoy a todos los empleados activos y guarda en el historial semanal",
            defaultCategory = "Nómina",
            defaultConcept = "Asistencia completa",
            defaultPaymentStatus = "PAID",
            createdByGemini = false,
            ruleSource = CustomAssistantPrompt.SOURCE_AI_STUDIO,
            enabled = true
        ),
        CustomAssistantPrompt(
            id = "default_attendance_today_absent",
            title = "Asistencia de Empleados: Faltó Empleado Hoy",
            triggerExample = "Asistencia de hoy: falto Esau",
            triggerVariations = listOf(
                "asistencia de hoy: faltó esau",
                "asistencia de hoy falto esau",
                "asistencia hoy: falto esau",
                "asistencia de hoy: falto [nombre de empleado]"
            ),
            matchMode = CustomAssistantPrompt.MATCH_SMART,
            expectedResponseTemplate = "✅ *Asistencia de hoy registrada por excepción*\n{{detalle_asistencia}}",
            actionType = CustomAssistantPrompt.ACTION_EMPLOYEE_ATTENDANCE,
            actionDescription = "Marca con falta al empleado mencionado hoy y asigna asistencia a todos los demás empleados activos no mencionados",
            defaultCategory = "Nómina",
            defaultConcept = "Asistencia con falta",
            defaultPaymentStatus = "PAID",
            createdByGemini = false,
            ruleSource = CustomAssistantPrompt.SOURCE_AI_STUDIO,
            enabled = true
        ),
        CustomAssistantPrompt(
            id = "default_assistant_commands_list",
            title = "Lista de Comandos del Asistente",
            triggerExample = "comandos",
            triggerVariations = listOf(
                "que puedes hacer por mi",
                "¿qué puedes hacer por mí?",
                "que puedes hacer",
                "lista de comandos",
                "ver comandos",
                "todos los comandos",
                "comandos disponibles",
                "ayuda"
            ),
            matchMode = CustomAssistantPrompt.MATCH_SMART,
            expectedResponseTemplate = "🤖 *GUÍA DE COMANDOS DEL ASISTENTE*",
            actionType = CustomAssistantPrompt.ACTION_QUERY_OR_INSTRUCTION,
            actionDescription = "Envía la guía completa con todos los comandos disponibles del asistente",
            defaultCategory = "Ayuda",
            defaultConcept = "Lista de comandos",
            defaultPaymentStatus = "PAID",
            createdByGemini = false,
            ruleSource = CustomAssistantPrompt.SOURCE_AI_STUDIO,
            enabled = true
        )
    )

    private fun loadDeletedDefaultIds(userId: String, context: Context?): Set<String> {
        if (context == null) return emptySet()
        return try {
            val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            prefs.getStringSet("$KEY_DELETED_DEFAULT_IDS_PREFIX$userId", emptySet()) ?: emptySet()
        } catch (_: Exception) {
            emptySet()
        }
    }

    private fun saveDeletedDefaultIds(userId: String, deletedIds: Set<String>, context: Context?) {
        if (context == null) return
        try {
            val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            prefs.edit().putStringSet("$KEY_DELETED_DEFAULT_IDS_PREFIX$userId", deletedIds).apply()
        } catch (_: Exception) {
        }
    }

    fun loadCustomPrompts(userId: String, context: Context? = null): List<CustomAssistantPrompt> {
        inMemoryCustomPrompts[userId]?.let { return it }
        val defaults = defaultCustomPrompts()
        if (context != null) {
            try {
                val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                val deletedDefaults = loadDeletedDefaultIds(userId, context)
                val raw = prefs.getString("$KEY_CUSTOM_PROMPTS_PREFIX$userId", null)
                if (!raw.isNullOrBlank()) {
                    val arr = JSONArray(raw)
                    val savedList = mutableListOf<CustomAssistantPrompt>()
                    for (i in 0 until arr.length()) {
                        val obj = arr.optJSONObject(i) ?: continue
                        val parsed = CustomAssistantPrompt.fromJson(obj)
                        if (parsed.id in DEPRECATED_CONFLICTING_RULE_IDS ||
                            parsed.actionType == CustomAssistantPrompt.ACTION_BULK_SALES_IMPORT
                        ) {
                            continue
                        }
                        // Backfill title and default variations if upgrading from older schema
                        val matchingDefault = defaults.firstOrNull { it.id == parsed.id }
                        val upgraded = if (matchingDefault != null) {
                            parsed.copy(
                                title = matchingDefault.title,
                                actionDescription = matchingDefault.actionDescription,
                                triggerExample = matchingDefault.triggerExample,
                                triggerVariations = (matchingDefault.triggerVariations + parsed.triggerVariations).distinct()
                            )
                        } else {
                            parsed
                        }
                        savedList.add(upgraded)
                    }
                    if (savedList.isNotEmpty()) {
                        val existingIds = savedList.map { it.id }.toSet()
                        val existingTriggers = savedList.map { it.triggerExample.trim().lowercase(Locale.ROOT) }.toSet()
                        val missingDefaults = defaults.filter { def ->
                            def.id !in existingIds &&
                                def.id !in deletedDefaults &&
                                def.triggerExample.trim().lowercase(Locale.ROOT) !in existingTriggers
                        }
                        val merged = savedList + missingDefaults
                        inMemoryCustomPrompts[userId] = merged
                        return merged
                    }
                }
            } catch (_: Exception) {
            }
        }
        inMemoryCustomPrompts[userId] = defaults
        return defaults
    }

    fun saveCustomPrompts(
        userId: String,
        prompts: List<CustomAssistantPrompt>,
        context: Context? = null
    ) {
        inMemoryCustomPrompts[userId] = prompts
        if (context != null) {
            try {
                // Track any default rules the user intentionally deleted so we don't re-add them on next launch
                val currentIds = prompts.map { it.id }.toSet()
                val allDefaultIds = defaultCustomPrompts().map { it.id }.toSet()
                val deletedDefaultIds = loadDeletedDefaultIds(userId, context) + (allDefaultIds - currentIds)
                saveDeletedDefaultIds(userId, deletedDefaultIds, context)

                val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                val arr = JSONArray()
                prompts.forEach { arr.put(it.toJson()) }
                prefs.edit().putString("$KEY_CUSTOM_PROMPTS_PREFIX$userId", arr.toString()).apply()
            } catch (_: Exception) {
            }
        }
        notifyUpdated()
    }

    fun restoreDefaultPrompts(userId: String, context: Context? = null): List<CustomAssistantPrompt> {
        saveDeletedDefaultIds(userId, emptySet(), context)
        val current = inMemoryCustomPrompts[userId].orEmpty()
        val defaults = defaultCustomPrompts()
        val customOnly = current.filter { p ->
            defaults.none { it.id == p.id } &&
                p.id !in DEPRECATED_CONFLICTING_RULE_IDS &&
                p.actionType != CustomAssistantPrompt.ACTION_BULK_SALES_IMPORT
        }
        val restored = customOnly + defaults
        saveCustomPrompts(userId, restored, context)
        return restored
    }

    fun restoreDefaultRules(userId: String, context: Context? = null): List<CustomAssistantPrompt> =
        restoreDefaultPrompts(userId, context)

    fun upsertCustomPrompt(
        userId: String,
        prompt: CustomAssistantPrompt,
        context: Context? = null
    ): List<CustomAssistantPrompt> {
        val current = loadCustomPrompts(userId, context)
        val index = current.indexOfFirst { it.id == prompt.id }
        val updated = if (index >= 0) {
            current.toMutableList().apply { set(index, prompt) }
        } else {
            listOf(prompt) + current
        }
        saveCustomPrompts(userId, updated, context)
        return updated
    }

    fun deleteCustomPrompt(
        userId: String,
        promptId: String,
        context: Context? = null
    ): List<CustomAssistantPrompt> {
        val current = loadCustomPrompts(userId, context)
        val updated = current.filterNot { it.id == promptId }
        saveCustomPrompts(userId, updated, context)
        return updated
    }

    fun isNotificationListenerEnabled(context: Context): Boolean {
        return try {
            val enabledListeners = Settings.Secure.getString(
                context.contentResolver,
                "enabled_notification_listeners"
            ).orEmpty()
            enabledListeners.contains(context.packageName)
        } catch (_: Exception) {
            false
        }
    }

    fun isWhatsAppInstalledOnDevice(context: Context): Boolean {
        val pm = context.packageManager
        val packages = listOf("com.whatsapp.w4b", "com.whatsapp")
        return packages.any { pkg ->
            try {
                pm.getPackageInfo(pkg, 0)
                true
            } catch (_: Exception) {
                false
            }
        }
    }

    fun saveLastNotificationStatus(context: Context, status: String) {
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit().putString(KEY_LAST_NOTIFICATION_STATUS, status).apply()
        notifyUpdated()
    }

    fun loadLastNotificationStatus(context: Context): String {
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        return prefs.getString(KEY_LAST_NOTIFICATION_STATUS, "").orEmpty()
    }

    fun loadConfig(context: Context): WhatsAppConnectionConfig {
        inMemoryConfig?.let { return it }
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val loaded = WhatsAppConnectionConfig(
            businessPhoneNumber = prefs.getString(
                KEY_BUSINESS_PHONE,
                WhatsAppConnectionConfig.DEFAULT_BUSINESS_PHONE
            ) ?: WhatsAppConnectionConfig.DEFAULT_BUSINESS_PHONE,
            personalSenderPhoneNumber = prefs.getString(
                KEY_PERSONAL_PHONE,
                WhatsAppConnectionConfig.DEFAULT_PERSONAL_SENDER_PHONE
            ) ?: WhatsAppConnectionConfig.DEFAULT_PERSONAL_SENDER_PHONE,
            personalSenderContactName = prefs.getString(
                KEY_PERSONAL_SENDER_NAME,
                WhatsAppConnectionConfig.DEFAULT_PERSONAL_SENDER_NAME
            ) ?: WhatsAppConnectionConfig.DEFAULT_PERSONAL_SENDER_NAME,
            autoProcessNotifications = prefs.getBoolean(KEY_AUTO_NOTIFICATIONS, true),
            restrictToSenderNumber = prefs.getBoolean(KEY_RESTRICT_SENDER_V2, true),
            defaultPosSellingPrice = prefs.getFloat(KEY_DEFAULT_POS_PRICE, 15.0f).toDouble(),
            defaultProductUnitPrice = prefs.getFloat(KEY_DEFAULT_PRODUCT_PRICE, 45.0f).toDouble()
        )
        inMemoryConfig = loaded
        return loaded
    }

    fun saveConfig(context: Context, config: WhatsAppConnectionConfig) {
        inMemoryConfig = config
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit()
            .putString(KEY_BUSINESS_PHONE, config.businessPhoneNumber.trim())
            .putString(KEY_PERSONAL_PHONE, config.personalSenderPhoneNumber.trim())
            .putString(
                KEY_PERSONAL_SENDER_NAME,
                config.personalSenderContactName.trim().ifBlank {
                    WhatsAppConnectionConfig.DEFAULT_PERSONAL_SENDER_NAME
                }
            )
            .putBoolean(KEY_AUTO_NOTIFICATIONS, config.autoProcessNotifications)
            .putBoolean(KEY_RESTRICT_SENDER_V2, config.restrictToSenderNumber)
            .putFloat(KEY_DEFAULT_POS_PRICE, config.defaultPosSellingPrice.toFloat())
            .putFloat(KEY_DEFAULT_PRODUCT_PRICE, config.defaultProductUnitPrice.toFloat())
            .apply()
        notifyUpdated()
    }

    fun loadMessages(context: Context, userId: String): List<AssistantChatMessage> {
        inMemoryMessages[userId]?.let { return it }
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val raw = prefs.getString("$KEY_MESSAGES_PREFIX$userId", null)
        if (raw.isNullOrBlank()) {
            val welcome = listOf(buildWelcomeMessage())
            inMemoryMessages[userId] = welcome
            return welcome
        }
        return try {
            val arr = JSONArray(raw)
            val list = mutableListOf<AssistantChatMessage>()
            for (i in 0 until arr.length()) {
                val obj = arr.optJSONObject(i) ?: continue
                list.add(AssistantChatMessage.fromJson(obj))
            }
            val resolved = if (list.isEmpty()) listOf(buildWelcomeMessage()) else list
            inMemoryMessages[userId] = resolved
            resolved
        } catch (_: Exception) {
            val welcome = listOf(buildWelcomeMessage())
            inMemoryMessages[userId] = welcome
            welcome
        }
    }

    fun saveMessages(context: Context, userId: String, messages: List<AssistantChatMessage>) {
        val trimmed = messages.takeLast(120)
        inMemoryMessages[userId] = trimmed
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val arr = JSONArray()
        trimmed.forEach { arr.put(it.toJson()) }
        prefs.edit().putString("$KEY_MESSAGES_PREFIX$userId", arr.toString()).apply()
        notifyUpdated()
    }

    fun appendMessage(
        userId: String,
        message: AssistantChatMessage,
        context: Context
    ): List<AssistantChatMessage> {
        val current = loadMessages(context, userId)
        val updated = (current + message).takeLast(120)
        saveMessages(context, userId, updated)
        return updated
    }

    fun clearMessages(userId: String, context: Context): List<AssistantChatMessage> {
        val welcome = listOf(buildWelcomeMessage())
        saveMessages(context, userId, welcome)
        return welcome
    }

    fun buildWelcomeMessage(): AssistantChatMessage {
        return AssistantChatMessage(
            id = "welcome_msg",
            senderPhone = WhatsAppConnectionConfig.DEFAULT_BUSINESS_PHONE,
            isFromUser = false,
            text = "🤖 *AutoResponder IA • Simulador en Tiempo Real*\n" +
                "• *Variaciones de Gasto:* \"pague \$300 de manteca\", \"\$300 de manteca (pagado)\", \"manteca 300 pagado\", \"paid \$300 for butter\"\n" +
                "• *Ventas separadas:* \"jaco 48, jacobo 60, Colonia 64\"\n" +
                "• *Ciclo interactivo:* \"ayer fueron 4 de leche, 2 kg de manteca y 400 de prensado\"\n" +
                "• *Consultas y parámetros:* \"cuanto llevamos de ventas hoy?\" ({{total_sales_today}})",
            actionBadges = listOf("AutoResponder • Reglas AI Studio + Gemini IA Activas")
        )
    }

    fun buildGeminiBuilderWelcomeMessage(): GeminiBuilderChatMessage {
        return GeminiBuilderChatMessage(
            id = "gemini_welcome_msg",
            isFromUser = false,
            text = "✨ *Hola, soy Gemini IA, tu programador de reglas tipo AutoResponder.*\n\n" +
                "Descríbeme en lenguaje natural:\n" +
                "1️⃣ *El mensaje y sus variaciones* que recibirás por WhatsApp\n" +
                "2️⃣ *El registro o acción* que ejecutará en la app\n" +
                "3️⃣ *La respuesta automática* (puedes usar parámetros como `{{total_sales_today}}`, `{{monto}}`, `{{concepto}}`)\n\n" +
                "Cada regla que creemos aparecerá inmediatamente en tu pestaña *Reglas* para que puedas editar sus variaciones y parámetros cuando quieras."
        )
    }

    fun loadGeminiBuilderMessages(context: Context, userId: String): List<GeminiBuilderChatMessage> {
        inMemoryGeminiMessages[userId]?.let { return it }
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val raw = prefs.getString("$KEY_GEMINI_BUILDER_MESSAGES_PREFIX$userId", null)
        if (raw.isNullOrBlank()) {
            val welcome = listOf(buildGeminiBuilderWelcomeMessage())
            inMemoryGeminiMessages[userId] = welcome
            return welcome
        }
        return try {
            val arr = JSONArray(raw)
            val list = mutableListOf<GeminiBuilderChatMessage>()
            for (i in 0 until arr.length()) {
                val obj = arr.optJSONObject(i) ?: continue
                list.add(GeminiBuilderChatMessage.fromJson(obj))
            }
            val resolved = if (list.isEmpty()) listOf(buildGeminiBuilderWelcomeMessage()) else list
            inMemoryGeminiMessages[userId] = resolved
            resolved
        } catch (_: Exception) {
            val welcome = listOf(buildGeminiBuilderWelcomeMessage())
            inMemoryGeminiMessages[userId] = welcome
            welcome
        }
    }

    fun saveGeminiBuilderMessages(
        context: Context,
        userId: String,
        messages: List<GeminiBuilderChatMessage>
    ) {
        val trimmed = messages.takeLast(80)
        inMemoryGeminiMessages[userId] = trimmed
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val arr = JSONArray()
        trimmed.forEach { arr.put(it.toJson()) }
        prefs.edit().putString("$KEY_GEMINI_BUILDER_MESSAGES_PREFIX$userId", arr.toString()).apply()
        notifyUpdated()
    }

    /**
     * Generates smart natural variations for a trigger phrase (e.g.,
     * "pague $300 de manteca" -> ["$300 de manteca (pagado)", "manteca 300 pagado", "paid $300 for manteca", "$300 de manteca"]).
     */
    fun generateSuggestedVariations(triggerPhrase: String, defaultConcept: String = ""): List<String> {
        val clean = triggerPhrase.trim()
        if (clean.isBlank()) return emptyList()

        val norm = Normalizer.normalize(clean, Normalizer.Form.NFD)
            .replace(Regex("\\p{Mn}+"), "")
            .lowercase(Locale.ROOT)
            .trim()

        val numMatch = Regex("""\d+(?:\.\d+)?""").find(norm)?.value ?: "300"
        val isPaid = norm.contains("pague") || norm.contains("pagado") || norm.contains("paid") || norm.contains("liquide")

        // Extract concept word
        val stopWords = setOf(
            "pague", "pagamos", "pagado", "pagada", "paid", "for", "de", "del", "la", "el", "los", "las",
            "un", "una", "por", "en", "hoy", "ayer", "pesos", "usd", "compre", "gaste", "cargo", "cargue",
            "a", "don", "dona"
        )
        val extractedConcept = defaultConcept.takeIf { it.isNotBlank() && !it.contains("{{") }
            ?: norm.replace(Regex("""\$?\d+(?:\.\d+)?"""), " ")
                .replace(Regex("""[^a-z0-9\s]"""), " ")
                .split(Regex("""\s+"""))
                .filter { it.length >= 3 && it !in stopWords }
                .joinToString(" ")
                .ifBlank { "manteca" }

        val suggestions = mutableListOf<String>()
        if (isPaid || norm.any { it.isDigit() }) {
            suggestions.add("pague $$numMatch de $extractedConcept")
            suggestions.add("$$numMatch de $extractedConcept (pagado)")
            suggestions.add("$extractedConcept $numMatch pagado")
            suggestions.add("paid $$numMatch for $extractedConcept")
            suggestions.add("$$numMatch for $extractedConcept (paid)")
            suggestions.add("$extractedConcept $numMatch paid")
            if (extractedConcept.equals("manteca", ignoreCase = true) || extractedConcept.equals("butter", ignoreCase = true)) {
                suggestions.add("paid $$numMatch for butter")
                suggestions.add("$$numMatch for butter (paid)")
                suggestions.add("butter $numMatch paid")
                suggestions.add("pague $$numMatch de manteca")
                suggestions.add("$$numMatch de manteca (pagado)")
                suggestions.add("manteca $numMatch pagado")
            }
        } else {
            suggestions.add("$clean hoy")
            suggestions.add("$clean esta semana")
            suggestions.add("mostrar $clean")
        }

        return suggestions
            .map { it.trim() }
            .filter { it.isNotBlank() && !it.equals(clean, ignoreCase = true) }
            .distinctBy { it.lowercase(Locale.ROOT) }
    }
}

fun defaultCustomPrompts(): List<CustomAssistantPrompt> =
    WhatsAppAssistantStorage.defaultCustomPrompts()

