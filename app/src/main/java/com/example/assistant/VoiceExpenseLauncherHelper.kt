package com.example.assistant

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import androidx.core.content.pm.ShortcutInfoCompat
import androidx.core.content.pm.ShortcutManagerCompat
import androidx.core.graphics.drawable.IconCompat
import com.example.R
import com.example.data.model.CategoryType
import com.example.data.model.InvestmentProduct
import com.example.data.model.LedgerCategory
import com.example.data.model.LedgerTransaction
import com.example.data.model.PaymentStatus
import com.example.data.model.TransactionType
import com.example.data.repository.LedgerRepository
import com.example.ui.components.ParsedVoiceExpense
import com.example.ui.components.formatQuantityMax2Decimals
import com.example.ui.components.roundQuantity2Decimals
import com.example.ui.components.translateUnitToSpanish
import com.example.ui.viewmodel.LedgerViewModel
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import java.util.UUID

data class VoiceExpenseCatalogSnapshot(
    val products: List<InvestmentProduct> = emptyList(),
    val categories: List<LedgerCategory> = emptyList()
)

object VoiceExpenseLauncherHelper {

    const val ACTION_VOICE_EXPENSE = "com.example.ACTION_VOICE_EXPENSE"
    const val EXTRA_PRESET_TEXT = "extra_voice_preset_text"
    const val EXTRA_FROM_CAR_MODE = "extra_voice_from_car_mode"
    const val EXTRA_BYPASS_CAR_MODE = "extra_bypass_car_mode"
    const val DEEP_LINK_URI = "finflow://gasto-voz"
    private const val PINNED_SHORTCUT_ID = "finflow_voice_expense_shortcut"
    private const val LAUNCHER_ALIAS_CLASS = "com.example.assistant.VoiceExpenseLauncherAlias"

    @Volatile
    var bypassCarModeInSession: Boolean = false

    @Volatile
    var suppressNextStopReset: Boolean = false

    fun createLaunchIntent(
        context: Context,
        presetText: String? = null,
        fromCarMode: Boolean = false
    ): Intent {
        return Intent(context, VoiceExpenseCaptureActivity::class.java).apply {
            action = ACTION_VOICE_EXPENSE
            if (!presetText.isNullOrBlank()) {
                putExtra(EXTRA_PRESET_TEXT, presetText.trim())
            }
            putExtra(EXTRA_FROM_CAR_MODE, fromCarMode)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
        }
    }

    fun launchVoiceExpenseCapture(
        context: Context,
        presetText: String? = null,
        fromCarMode: Boolean = false
    ) {
        if (!fromCarMode) {
            bypassCarModeInSession = true
            suppressNextStopReset = true
        }
        runCatching {
            context.startActivity(createLaunchIntent(context, presetText, fromCarMode))
        }
    }

    fun launchMainAppBypassingCarMode(context: Context) {
        bypassCarModeInSession = true
        runCatching {
            val intent = Intent(context, com.example.MainActivity::class.java).apply {
                putExtra(EXTRA_BYPASS_CAR_MODE, true)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)
            }
            context.startActivity(intent)
        }
    }

    fun isVoiceLauncherAliasEnabled(context: Context): Boolean {
        return try {
            val component = ComponentName(context.packageName, LAUNCHER_ALIAS_CLASS)
            val state = context.packageManager.getComponentEnabledSetting(component)
            state == PackageManager.COMPONENT_ENABLED_STATE_ENABLED
        } catch (_: Throwable) {
            false
        }
    }

    fun setVoiceLauncherAliasEnabled(context: Context, enabled: Boolean): Boolean {
        return try {
            val component = ComponentName(context.packageName, LAUNCHER_ALIAS_CLASS)
            val newState = if (enabled) {
                PackageManager.COMPONENT_ENABLED_STATE_ENABLED
            } else {
                PackageManager.COMPONENT_ENABLED_STATE_DISABLED
            }
            context.packageManager.setComponentEnabledSetting(
                component,
                newState,
                PackageManager.DONT_KILL_APP
            )
            true
        } catch (_: Throwable) {
            false
        }
    }

    fun canPinShortcut(context: Context): Boolean {
        return runCatching {
            ShortcutManagerCompat.isRequestPinShortcutSupported(context)
        }.getOrDefault(false)
    }

    fun requestPinVoiceShortcut(context: Context): Boolean {
        return try {
            if (!ShortcutManagerCompat.isRequestPinShortcutSupported(context)) {
                return false
            }
            val launchIntent = Intent(context, VoiceExpenseCaptureActivity::class.java).apply {
                action = ACTION_VOICE_EXPENSE
            }
            val shortcut = ShortcutInfoCompat.Builder(context, PINNED_SHORTCUT_ID)
                .setShortLabel(context.getString(R.string.voice_shortcut_short_label))
                .setLongLabel(context.getString(R.string.voice_shortcut_long_label))
                .setIcon(IconCompat.createWithResource(context, R.drawable.ic_voice_expense_shortcut))
                .setIntent(launchIntent)
                .build()
            ShortcutManagerCompat.requestPinShortcut(context, shortcut, null)
        } catch (_: Throwable) {
            false
        }
    }

    suspend fun loadCatalogSnapshot(context: Context): VoiceExpenseCatalogSnapshot = withContext(Dispatchers.IO) {
        val uid = Firebase.auth.currentUser?.uid
        if (uid.isNullOrBlank()) return@withContext VoiceExpenseCatalogSnapshot()
        try {
            val appCtx = context.applicationContext
            val dbId = appCtx.getString(R.string.firestore_database_id)
            val db = FirebaseFirestore.getInstance(dbId)
            LedgerRepository.enableOfflinePersistenceSafely(db)
            val repo = LedgerRepository(db)
            val products = withTimeoutOrNull(1800L) {
                repo.observeInvestmentProducts(uid).first()
            }.orEmpty()
            val categories = withTimeoutOrNull(1800L) {
                repo.observeCategories(uid).first()
            }.orEmpty()
            VoiceExpenseCatalogSnapshot(products = products, categories = categories)
        } catch (_: Throwable) {
            VoiceExpenseCatalogSnapshot()
        }
    }

    private fun buildLedgerTransaction(
        uid: String,
        parsed: ParsedVoiceExpense
    ): LedgerTransaction {
        val matchedProd = parsed.matchedProduct
        val (year, week) = LedgerTransaction.computeYearAndWeek(parsed.dateMillis)
        val cleanCategory = parsed.category.trim().ifBlank {
            matchedProd?.category?.ifBlank { "Inversión" } ?: "Transporte"
        }

        val isInvestmentCategory = matchedProd != null ||
            cleanCategory.equals("Inversión", ignoreCase = true) ||
            cleanCategory.equals("Inversion", ignoreCase = true)

        val isFreeSale = matchedProd?.isFreeSale == true
        val resolvedUnitPrice = when {
            isFreeSale -> parsed.amount
            parsed.unitPrice > 0.0 -> parsed.unitPrice
            matchedProd != null && matchedProd.pricePerUnit > 0.0 -> matchedProd.pricePerUnit
            else -> 0.0
        }
        val resolvedQuantity = when {
            isFreeSale -> 1.0
            parsed.quantity > 0.0 -> roundQuantity2Decimals(parsed.quantity)
            matchedProd != null && resolvedUnitPrice > 0.0 -> roundQuantity2Decimals(parsed.amount / resolvedUnitPrice)
            else -> 0.0
        }
        val resolvedUnitBase = when {
            isFreeSale -> "venta_libre"
            parsed.unit.isNotBlank() -> translateUnitToSpanish(parsed.unit, 1.0)
            matchedProd != null && matchedProd.unit.isNotBlank() -> translateUnitToSpanish(matchedProd.unit, 1.0)
            else -> ""
        }
        val resolvedUnitPlural = if (resolvedUnitBase.isNotBlank() && !isFreeSale) {
            translateUnitToSpanish(resolvedUnitBase, resolvedQuantity)
        } else {
            ""
        }
        val formattedQty = if (resolvedQuantity > 0.0) formatQuantityMax2Decimals(resolvedQuantity) else ""

        val cleanReason = when {
            parsed.reason.trim().isNotBlank() -> parsed.reason.trim()
            matchedProd != null && !isFreeSale && formattedQty.isNotBlank() && resolvedUnitPlural.isNotBlank() ->
                "${matchedProd.name} ($formattedQty $resolvedUnitPlural)"
            matchedProd != null -> matchedProd.name
            else -> "Gasto por voz"
        }

        val detailsText = buildString {
            when {
                isFreeSale -> {
                    append("Venta libre • $${LedgerViewModel.formatAmount(parsed.amount)}")
                }
                formattedQty.isNotBlank() && resolvedUnitPlural.isNotBlank() && resolvedUnitPrice > 0.0 -> {
                    if (parsed.isQuantityBased) {
                        append("$formattedQty $resolvedUnitPlural × $${LedgerViewModel.formatAmount(resolvedUnitPrice)}/$resolvedUnitBase")
                    } else {
                        append("$formattedQty $resolvedUnitPlural • $${LedgerViewModel.formatAmount(parsed.amount)} ($${LedgerViewModel.formatAmount(resolvedUnitPrice)}/$resolvedUnitBase)")
                    }
                }
                parsed.calculationSummary.isNotBlank() -> {
                    append(parsed.calculationSummary)
                }
            }
            if (parsed.rawTranscript.isNotBlank()) {
                if (isNotEmpty()) append(" • ")
                append("Dictado por voz: \"${parsed.rawTranscript}\"")
            } else if (isEmpty()) {
                append("Registrado por voz")
            }
        }

        return LedgerTransaction(
            id = UUID.randomUUID().toString(),
            userId = uid,
            type = TransactionType.EXPENSE.name,
            dateMillis = parsed.dateMillis,
            year = year,
            weekOfYear = week,
            category = cleanCategory,
            categoryType = if (isInvestmentCategory) CategoryType.INVESTMENT.name else CategoryType.CUSTOM.name,
            amount = roundQuantity2Decimals(parsed.amount),
            grossAmount = roundQuantity2Decimals(parsed.amount),
            deductedExpenseAmount = 0.0,
            gorditasSold = 0L,
            productId = matchedProd?.id.orEmpty(),
            productName = matchedProd?.name.orEmpty(),
            productUnit = resolvedUnitBase,
            productQuantity = resolvedQuantity,
            productUnitPrice = resolvedUnitPrice,
            paymentStatus = parsed.paymentStatus.name,
            reason = cleanReason,
            details = detailsText
        )
    }

    suspend fun saveParsedVoiceExpense(
        context: Context,
        parsed: ParsedVoiceExpense
    ): Result<LedgerTransaction> {
        return saveParsedVoiceExpenses(context, listOf(parsed)).map { it.first() }
    }

    suspend fun saveParsedVoiceExpenses(
        context: Context,
        expenses: List<ParsedVoiceExpense>
    ): Result<List<LedgerTransaction>> = withContext(Dispatchers.IO) {
        val uid = Firebase.auth.currentUser?.uid
        if (uid.isNullOrBlank()) {
            return@withContext Result.failure(
                IllegalStateException("Inicia sesión en FinFlow para guardar gastos por voz.")
            )
        }
        val validExpenses = expenses.filter { it.amount > 0.0 }
        if (validExpenses.isEmpty()) {
            return@withContext Result.failure(
                IllegalArgumentException("El monto debe ser mayor a $0.")
            )
        }

        try {
            val appCtx = context.applicationContext
            val dbId = appCtx.getString(R.string.firestore_database_id)
            val db = FirebaseFirestore.getInstance(dbId)
            LedgerRepository.enableOfflinePersistenceSafely(db)
            val repo = LedgerRepository(db)

            val txList = validExpenses.map { buildLedgerTransaction(uid, it) }
            val saveResult = if (txList.size == 1) {
                repo.addTransactionWithSync(txList.first()).map { 1 }
            } else {
                repo.batchUpsertTransactions(txList)
            }
            if (saveResult.isSuccess) {
                triggerGentleHaptic(appCtx)
                Result.success(txList)
            } else {
                Result.failure(saveResult.exceptionOrNull() ?: IllegalStateException("No se pudo guardar el gasto."))
            }
        } catch (e: Throwable) {
            Result.failure(e)
        }
    }

    fun buildSpokenConfirmationText(parsed: ParsedVoiceExpense): String {
        val amountSpeech = formatQuantityMax2Decimals(parsed.amount)
        val statusSuffix = if (parsed.paymentStatus == PaymentStatus.PENDING) {
            " como pendiente"
        } else {
            ""
        }
        val prod = parsed.matchedProduct
        if (prod != null && !prod.isFreeSale && parsed.quantity > 0.0 && parsed.unit.isNotBlank()) {
            val qtySpeech = formatQuantityMax2Decimals(parsed.quantity)
            val unitSpeech = translateUnitToSpanish(parsed.unit, parsed.quantity)
            return "Listo, guardé $qtySpeech $unitSpeech de ${prod.name} por $amountSpeech pesos$statusSuffix."
        }
        return "Listo, guardé $amountSpeech pesos de ${parsed.reason}$statusSuffix."
    }

    fun buildSpokenConfirmationText(expenses: List<ParsedVoiceExpense>): String {
        if (expenses.isEmpty()) return ""
        if (expenses.size == 1) return buildSpokenConfirmationText(expenses.first())

        val totalAmount = formatQuantityMax2Decimals(roundQuantity2Decimals(expenses.sumOf { it.amount }))
        val itemDescriptions = expenses.take(4).map { item ->
            val amt = formatQuantityMax2Decimals(item.amount)
            val prod = item.matchedProduct
            if (prod != null && !prod.isFreeSale && item.quantity > 0.0 && item.unit.isNotBlank()) {
                val qty = formatQuantityMax2Decimals(item.quantity)
                val unit = translateUnitToSpanish(item.unit, item.quantity)
                "$qty $unit de ${prod.name} por $amt pesos"
            } else {
                "${item.reason} por $amt pesos"
            }
        }
        val joined = when (itemDescriptions.size) {
            1 -> itemDescriptions.first()
            2 -> "${itemDescriptions[0]} y ${itemDescriptions[1]}"
            else -> itemDescriptions.dropLast(1).joinToString(", ") + " y " + itemDescriptions.last()
        }
        val extraSuffix = if (expenses.size > 4) " y ${expenses.size - 4} más" else ""
        return "Listo, guardé ${expenses.size} gastos: $joined$extraSuffix. Total $totalAmount pesos."
    }

    private fun triggerGentleHaptic(context: Context) {
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                val vm = context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager
                vm?.defaultVibrator?.vibrate(
                    VibrationEffect.createOneShot(60L, VibrationEffect.DEFAULT_AMPLITUDE)
                )
            } else {
                @Suppress("DEPRECATION")
                val vibrator = context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    vibrator?.vibrate(
                        VibrationEffect.createOneShot(60L, VibrationEffect.DEFAULT_AMPLITUDE)
                    )
                } else {
                    @Suppress("DEPRECATION")
                    vibrator?.vibrate(60L)
                }
            }
        } catch (_: Throwable) {
        }
    }
}
