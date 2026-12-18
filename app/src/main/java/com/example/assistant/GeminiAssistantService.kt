package com.example.assistant

import com.example.data.model.InvestmentProduct
import com.example.data.model.PointOfSale
import org.json.JSONObject

sealed interface GeminiChatUiState {
    data object Idle : GeminiChatUiState
    data object Loading : GeminiChatUiState
    data class Success(val response: GeminiRuleBuilderResponse) : GeminiChatUiState
    data class Error(val message: String) : GeminiChatUiState
}

data class GeminiRuleBuilderResponse(
    val isRuleReady: Boolean,
    val assistantReply: String,
    val triggerExample: String,
    val actionType: String,
    val actionDescription: String,
    val defaultCategory: String,
    val defaultConcept: String,
    val defaultPaymentStatus: String,
    val confirmationReplyTemplate: String,
    val title: String = "",
    val triggerVariations: List<String> = emptyList()
) {
    fun toCustomAssistantPrompt(): CustomAssistantPrompt? {
        if (!isRuleReady || triggerExample.isBlank() || confirmationReplyTemplate.isBlank()) {
            return null
        }
        val cleanTrigger = triggerExample.trim()
        val effectiveVariations = if (triggerVariations.isNotEmpty()) {
            triggerVariations.map { it.trim() }.filter { it.isNotBlank() && !it.equals(cleanTrigger, ignoreCase = true) }
        } else {
            WhatsAppAssistantStorage.generateSuggestedVariations(cleanTrigger, defaultConcept).take(5)
        }
        return CustomAssistantPrompt(
            title = title.trim().ifBlank { actionDescription.trim() },
            triggerExample = cleanTrigger,
            triggerVariations = effectiveVariations,
            matchMode = CustomAssistantPrompt.MATCH_SMART,
            expectedResponseTemplate = confirmationReplyTemplate.trim(),
            actionType = actionType.ifBlank { CustomAssistantPrompt.ACTION_QUERY_OR_INSTRUCTION },
            actionDescription = actionDescription.trim(),
            defaultCategory = defaultCategory.trim().ifBlank { "Operación" },
            defaultConcept = defaultConcept.trim(),
            defaultPaymentStatus = defaultPaymentStatus.trim().uppercase().let {
                if (it == "PAID" || it == "PAGADO") "PAID" else "PENDING"
            },
            createdByGemini = true,
            ruleSource = CustomAssistantPrompt.SOURCE_GEMINI_AI,
            enabled = true
        )
    }
}

object GeminiAssistantService {

    suspend fun processRuleBuilderMessage(
        userMessage: String,
        chatHistory: List<GeminiBuilderChatMessage>,
        pointsOfSale: List<PointOfSale>,
        investmentProducts: List<InvestmentProduct>,
        existingPrompts: List<CustomAssistantPrompt>
    ): GeminiRuleBuilderResponse {
        val cleanMsg = userMessage.trim()
        val variations = WhatsAppAssistantStorage.generateSuggestedVariations(cleanMsg, "").take(5)
        return GeminiRuleBuilderResponse(
            isRuleReady = cleanMsg.isNotBlank(),
            assistantReply = "Regla local configurada con las reglas establecidas.",
            title = cleanMsg.take(40),
            triggerExample = cleanMsg,
            triggerVariations = variations,
            actionType = CustomAssistantPrompt.ACTION_QUERY_OR_INSTRUCTION,
            actionDescription = "Regla programable local",
            defaultCategory = "Operación",
            defaultConcept = "",
            defaultPaymentStatus = "PENDING",
            confirmationReplyTemplate = "✅ Instrucción procesada: {{concepto}} {{monto}}"
        )
    }

    fun parseStructuredRuleJson(jsonString: String): GeminiRuleBuilderResponse {
        val json = JSONObject(jsonString)
        val variationsList = mutableListOf<String>()
        val arr = json.optJSONArray("triggerVariations")
        if (arr != null) {
            for (i in 0 until arr.length()) {
                val item = arr.optString(i).trim()
                if (item.isNotBlank()) variationsList.add(item)
            }
        }
        return GeminiRuleBuilderResponse(
            isRuleReady = json.optBoolean("isRuleReady", false),
            assistantReply = json.optString("assistantReply", ""),
            title = json.optString("title", ""),
            triggerExample = json.optString("triggerExample", ""),
            triggerVariations = variationsList,
            actionType = json.optString(
                "actionType",
                CustomAssistantPrompt.ACTION_QUERY_OR_INSTRUCTION
            ),
            actionDescription = json.optString("actionDescription", ""),
            defaultCategory = json.optString("defaultCategory", "Operación"),
            defaultConcept = json.optString("defaultConcept", ""),
            defaultPaymentStatus = json.optString("defaultPaymentStatus", "PENDING"),
            confirmationReplyTemplate = json.optString("confirmationReplyTemplate", "")
        )
    }
}
