package com.example.ui.components

import android.content.Context
import android.graphics.Color as AndroidColor
import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

enum class StopwatchColorPreset(
    val id: String,
    val label: String,
    val primaryHex: String,
    val secondaryHex: String,
    val sparkHex: String,
    val deepHex: String,
    val trackHex: String,
    val innerTrackHex: String,
    val borderHex: String,
    val textHex: String
) {
    FIRE(
        id = "FIRE",
        label = "Fuego",
        primaryHex = "#F97316",
        secondaryHex = "#EA580C",
        sparkHex = "#FEF08A",
        deepHex = "#7F1D1D",
        trackHex = "#111318",
        innerTrackHex = "#1A1D24",
        borderHex = "#F97316",
        textHex = "#FFFFFF"
    ),
    EMERALD(
        id = "EMERALD",
        label = "Esmeralda",
        primaryHex = "#10B981",
        secondaryHex = "#059669",
        sparkHex = "#A7F3D0",
        deepHex = "#064E3B",
        trackHex = "#0B1411",
        innerTrackHex = "#11221C",
        borderHex = "#34D399",
        textHex = "#FFFFFF"
    ),
    OCEAN(
        id = "OCEAN",
        label = "Océano",
        primaryHex = "#38BDF8",
        secondaryHex = "#0284C7",
        sparkHex = "#BAE6FD",
        deepHex = "#0C4A6E",
        trackHex = "#0B1320",
        innerTrackHex = "#132036",
        borderHex = "#38BDF8",
        textHex = "#FFFFFF"
    ),
    GOLD(
        id = "GOLD",
        label = "Oro",
        primaryHex = "#F59E0B",
        secondaryHex = "#D97706",
        sparkHex = "#FEF08A",
        deepHex = "#78350F",
        trackHex = "#16120B",
        innerTrackHex = "#241D11",
        borderHex = "#FBBF24",
        textHex = "#FFFFFF"
    ),
    RUBY(
        id = "RUBY",
        label = "Rubí",
        primaryHex = "#F43F5E",
        secondaryHex = "#E11D48",
        sparkHex = "#FECDD3",
        deepHex = "#881337",
        trackHex = "#190D13",
        innerTrackHex = "#28131E",
        borderHex = "#FB7185",
        textHex = "#FFFFFF"
    ),
    MONO(
        id = "MONO",
        label = "Minimal",
        primaryHex = "#E2E8F0",
        secondaryHex = "#94A3B8",
        sparkHex = "#FFFFFF",
        deepHex = "#334155",
        trackHex = "#0F172A",
        innerTrackHex = "#1E293B",
        borderHex = "#CBD5E1",
        textHex = "#FFFFFF"
    );

    val primaryColor: Color get() = Color(AndroidColor.parseColor(primaryHex))
    val secondaryColor: Color get() = Color(AndroidColor.parseColor(secondaryHex))
    val sparkColor: Color get() = Color(AndroidColor.parseColor(sparkHex))
    val deepColor: Color get() = Color(AndroidColor.parseColor(deepHex))
    val trackColor: Color get() = Color(AndroidColor.parseColor(trackHex))
    val innerTrackColor: Color get() = Color(AndroidColor.parseColor(innerTrackHex))
    val borderColor: Color get() = Color(AndroidColor.parseColor(borderHex))
    val textColor: Color get() = Color(AndroidColor.parseColor(textHex))

    companion object {
        fun fromId(raw: String): StopwatchColorPreset {
            return entries.firstOrNull { it.id.equals(raw.trim(), ignoreCase = true) } ?: FIRE
        }
    }
}

@Immutable
data class StopwatchAppearanceConfig(
    val scalePercent: Int = 100,
    val fontOption: ProductionTableFontOption = ProductionTableFontOption.JETBRAINS_MONO,
    val colorPreset: StopwatchColorPreset = StopwatchColorPreset.FIRE,
    val isBold: Boolean = true,
    val backgroundAlpha: Float = 0.95f,
    val showFireEffect: Boolean = true,
    val showBorder: Boolean = true,
    val alwaysShowTopBarIcon: Boolean = false
) {
    val scaleFactor: Float
        get() = scalePercent.coerceIn(80, 135) / 100f

    fun shouldShowTopBarIcon(hourOfDay: Int, isTimerActive: Boolean): Boolean {
        return alwaysShowTopBarIcon || isTimerActive || isWithinScheduledTopBarHours(hourOfDay)
    }

    fun encode(): String {
        val alphaPct = (backgroundAlpha.coerceIn(0.55f, 1.0f) * 100).toInt()
        val boldBit = if (isBold) "1" else "0"
        val fireBit = if (showFireEffect) "1" else "0"
        val borderBit = if (showBorder) "1" else "0"
        val alwaysShowBit = if (alwaysShowTopBarIcon) "1" else "0"
        return "${scalePercent.coerceIn(80, 135)};${fontOption.id};${colorPreset.id};$boldBit;$alphaPct;$fireBit;$borderBit;$alwaysShowBit"
    }

    companion object {
        const val SCHEDULED_START_HOUR = 5
        const val SCHEDULED_END_HOUR_EXCLUSIVE = 13

        fun isWithinScheduledTopBarHours(hourOfDay: Int): Boolean {
            return hourOfDay in SCHEDULED_START_HOUR until SCHEDULED_END_HOUR_EXCLUSIVE
        }

        fun decode(raw: String?): StopwatchAppearanceConfig {
            if (raw.isNullOrBlank()) return StopwatchAppearanceConfig()
            val parts = raw.split(";")
            if (parts.size < 4) return StopwatchAppearanceConfig()
            return StopwatchAppearanceConfig(
                scalePercent = parts.getOrNull(0)?.toIntOrNull()?.coerceIn(80, 135) ?: 100,
                fontOption = ProductionTableFontOption.fromId(parts.getOrNull(1).orEmpty()),
                colorPreset = StopwatchColorPreset.fromId(parts.getOrNull(2).orEmpty()),
                isBold = parts.getOrNull(3) != "0",
                backgroundAlpha = (parts.getOrNull(4)?.toIntOrNull()?.coerceIn(55, 100) ?: 95) / 100f,
                showFireEffect = parts.getOrNull(5) != "0",
                showBorder = parts.getOrNull(6) != "0",
                alwaysShowTopBarIcon = parts.getOrNull(7) == "1"
            )
        }
    }
}

@Immutable
data class LastNavigationState(
    val tabName: String,
    val previousTabBeforeSettingsName: String,
    val selectedPaymentPlanId: String?
)

/**
 * Stores operational preferences for Taxi fare (Colonia POS), Floating Stopwatch styling,
 * voice mode flags, and last-visited navigation memory.
 */
object AppOperationalPreferences {
    private const val PREFS_NAME = "finflow_operational_prefs"
    private const val KEY_TAXI_FARE = "colonia_taxi_fare_amount"
    private const val KEY_STOPWATCH_CONFIG = "stopwatch_appearance_config_v1"
    private const val KEY_DISMISSED_AUTO_PAYROLL_PLANS = "dismissed_auto_payroll_plan_ids_v1"
    private const val KEY_EXPENSE_WHATSAPP_PHONE = "expense_share_whatsapp_phone_v1"
    private const val KEY_EXPENSE_WHATSAPP_INCLUDE_PRIOR_DEBT = "expense_share_wa_include_prior_debt_v1"
    private const val KEY_EXPENSE_WHATSAPP_SURPLUS_MEMORY_ENABLED = "expense_share_wa_surplus_memory_enabled_v1"
    private const val KEY_EXPENSE_WHATSAPP_SAVED_SURPLUS = "expense_share_wa_saved_surplus_v1"
    private const val KEY_VOICE_AUTO_SAVE_ENABLED = "voice_expense_auto_save_enabled_v1"
    private const val KEY_VOICE_TTS_FEEDBACK_ENABLED = "voice_expense_tts_feedback_enabled_v1"
    private const val KEY_VOICE_CAR_MODE_ON_LAUNCH = "voice_expense_car_mode_on_launch_v1"
    private const val KEY_LAST_VOICE_ASSISTANT_TRACE = "voice_expense_last_assistant_trace_v1"
    private const val KEY_LAST_NAV_USER_ID = "last_nav_user_id_v1"
    private const val KEY_LAST_NAV_TAB = "last_nav_tab_v1"
    private const val KEY_LAST_NAV_PREV_TAB = "last_nav_prev_tab_v1"
    private const val KEY_LAST_NAV_PLAN_ID = "last_nav_plan_id_v1"
    private const val KEY_LONG_PRESS_BURST_ENABLED = "long_press_success_burst_enabled_v1"
    private const val KEY_AGUINALDO_WEEKLY_PERCENT = "aguinaldo_weekly_salary_percent_v1"

    const val DEFAULT_TAXI_FARE = 25.0
    const val DEFAULT_EXPENSE_WHATSAPP_PHONE = "+528712761279"
    const val DEFAULT_AGUINALDO_WEEKLY_PERCENT = 10.0

    private val _taxiFareFlow = MutableStateFlow(DEFAULT_TAXI_FARE)
    val taxiFareFlow: StateFlow<Double> = _taxiFareFlow.asStateFlow()

    private val _stopwatchConfigFlow = MutableStateFlow(StopwatchAppearanceConfig())
    val stopwatchConfigFlow: StateFlow<StopwatchAppearanceConfig> = _stopwatchConfigFlow.asStateFlow()

    private val _expenseWhatsAppPhoneFlow = MutableStateFlow(DEFAULT_EXPENSE_WHATSAPP_PHONE)
    val expenseWhatsAppPhoneFlow: StateFlow<String> = _expenseWhatsAppPhoneFlow.asStateFlow()

    private val _expenseWhatsAppIncludePriorDebtFlow = MutableStateFlow(true)
    val expenseWhatsAppIncludePriorDebtFlow: StateFlow<Boolean> = _expenseWhatsAppIncludePriorDebtFlow.asStateFlow()

    private val _expenseWhatsAppSurplusMemoryEnabledFlow = MutableStateFlow(true)
    val expenseWhatsAppSurplusMemoryEnabledFlow: StateFlow<Boolean> = _expenseWhatsAppSurplusMemoryEnabledFlow.asStateFlow()

    private val _expenseWhatsAppSavedSurplusFlow = MutableStateFlow(0.0)
    val expenseWhatsAppSavedSurplusFlow: StateFlow<Double> = _expenseWhatsAppSavedSurplusFlow.asStateFlow()

    private val _voiceAutoSaveEnabledFlow = MutableStateFlow(true)
    val voiceAutoSaveEnabledFlow: StateFlow<Boolean> = _voiceAutoSaveEnabledFlow.asStateFlow()

    private val _voiceTtsFeedbackEnabledFlow = MutableStateFlow(true)
    val voiceTtsFeedbackEnabledFlow: StateFlow<Boolean> = _voiceTtsFeedbackEnabledFlow.asStateFlow()

    private val _voiceCarModeOnLaunchFlow = MutableStateFlow(false)
    val voiceCarModeOnLaunchFlow: StateFlow<Boolean> = _voiceCarModeOnLaunchFlow.asStateFlow()

    private val _lastVoiceAssistantTraceFlow = MutableStateFlow("")
    val lastVoiceAssistantTraceFlow: StateFlow<String> = _lastVoiceAssistantTraceFlow.asStateFlow()

    private val _longPressBurstEnabledFlow = MutableStateFlow(true)
    val longPressBurstEnabledFlow: StateFlow<Boolean> = _longPressBurstEnabledFlow.asStateFlow()

    private val _aguinaldoWeeklyPercentFlow = MutableStateFlow(DEFAULT_AGUINALDO_WEEKLY_PERCENT)
    val aguinaldoWeeklyPercentFlow: StateFlow<Double> = _aguinaldoWeeklyPercentFlow.asStateFlow()

    private val dismissedAutoPayrollIds = java.util.Collections.synchronizedSet(HashSet<String>())
    @Volatile
    private var appPrefsRef: android.content.SharedPreferences? = null

    @Volatile
    private var loaded = false

    fun ensureLoaded(context: Context) {
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        appPrefsRef = prefs
        if (loaded) return
        val rawFare = java.lang.Double.longBitsToDouble(
            prefs.getLong(KEY_TAXI_FARE, java.lang.Double.doubleToRawLongBits(DEFAULT_TAXI_FARE))
        )
        val safeFare = if (rawFare.isNaN() || rawFare <= 0.0) DEFAULT_TAXI_FARE else rawFare
        _taxiFareFlow.value = safeFare

        val encodedSw = prefs.getString(KEY_STOPWATCH_CONFIG, null)
        _stopwatchConfigFlow.value = StopwatchAppearanceConfig.decode(encodedSw)

        val savedExpenseWaPhone = prefs.getString(KEY_EXPENSE_WHATSAPP_PHONE, null)
            ?.trim()
            ?.takeIf { it.isNotEmpty() }
            ?: DEFAULT_EXPENSE_WHATSAPP_PHONE
        _expenseWhatsAppPhoneFlow.value = savedExpenseWaPhone

        _expenseWhatsAppIncludePriorDebtFlow.value =
            prefs.getBoolean(KEY_EXPENSE_WHATSAPP_INCLUDE_PRIOR_DEBT, true)

        _expenseWhatsAppSurplusMemoryEnabledFlow.value =
            prefs.getBoolean(KEY_EXPENSE_WHATSAPP_SURPLUS_MEMORY_ENABLED, true)

        val rawSavedSurplus = java.lang.Double.longBitsToDouble(
            prefs.getLong(
                KEY_EXPENSE_WHATSAPP_SAVED_SURPLUS,
                java.lang.Double.doubleToRawLongBits(0.0)
            )
        )
        _expenseWhatsAppSavedSurplusFlow.value =
            if (rawSavedSurplus.isNaN() || rawSavedSurplus.isInfinite() || rawSavedSurplus < 0.01) {
                0.0
            } else {
                kotlin.math.round(rawSavedSurplus * 100.0) / 100.0
            }

        _voiceAutoSaveEnabledFlow.value =
            prefs.getBoolean(KEY_VOICE_AUTO_SAVE_ENABLED, true)

        _voiceTtsFeedbackEnabledFlow.value =
            prefs.getBoolean(KEY_VOICE_TTS_FEEDBACK_ENABLED, true)

        _voiceCarModeOnLaunchFlow.value =
            prefs.getBoolean(KEY_VOICE_CAR_MODE_ON_LAUNCH, false)

        _lastVoiceAssistantTraceFlow.value =
            prefs.getString(KEY_LAST_VOICE_ASSISTANT_TRACE, "").orEmpty()

        _longPressBurstEnabledFlow.value =
            prefs.getBoolean(KEY_LONG_PRESS_BURST_ENABLED, true)

        val rawAguinaldoPct = java.lang.Double.longBitsToDouble(
            prefs.getLong(
                KEY_AGUINALDO_WEEKLY_PERCENT,
                java.lang.Double.doubleToRawLongBits(DEFAULT_AGUINALDO_WEEKLY_PERCENT)
            )
        )
        _aguinaldoWeeklyPercentFlow.value =
            if (rawAguinaldoPct.isNaN() || rawAguinaldoPct.isInfinite() || rawAguinaldoPct < 1.0 || rawAguinaldoPct > 50.0) {
                DEFAULT_AGUINALDO_WEEKLY_PERCENT
            } else {
                kotlin.math.round(rawAguinaldoPct * 10.0) / 10.0
            }

        val savedDismissed = prefs.getStringSet(KEY_DISMISSED_AUTO_PAYROLL_PLANS, emptySet()).orEmpty()
        dismissedAutoPayrollIds.addAll(savedDismissed)
        loaded = true
    }

    fun recordVoiceAssistantTrace(context: Context, source: String, detail: String) {
        val time = java.text.SimpleDateFormat("HH:mm:ss", java.util.Locale.getDefault())
            .format(java.util.Date())
        val entry = "$time • [$source] $detail"
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        appPrefsRef = prefs
        prefs.edit().putString(KEY_LAST_VOICE_ASSISTANT_TRACE, entry).apply()
        _lastVoiceAssistantTraceFlow.value = entry
    }

    fun isVoiceAutoSaveEnabled(context: Context): Boolean {
        ensureLoaded(context)
        return _voiceAutoSaveEnabledFlow.value
    }

    fun setVoiceAutoSaveEnabled(context: Context, enabled: Boolean) {
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        appPrefsRef = prefs
        prefs.edit().putBoolean(KEY_VOICE_AUTO_SAVE_ENABLED, enabled).apply()
        _voiceAutoSaveEnabledFlow.value = enabled
        loaded = true
    }

    fun isVoiceTtsFeedbackEnabled(context: Context): Boolean {
        ensureLoaded(context)
        return _voiceTtsFeedbackEnabledFlow.value
    }

    fun setVoiceTtsFeedbackEnabled(context: Context, enabled: Boolean) {
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        appPrefsRef = prefs
        prefs.edit().putBoolean(KEY_VOICE_TTS_FEEDBACK_ENABLED, enabled).apply()
        _voiceTtsFeedbackEnabledFlow.value = enabled
        loaded = true
    }

    fun isVoiceCarModeOnLaunchEnabled(context: Context): Boolean {
        ensureLoaded(context)
        return _voiceCarModeOnLaunchFlow.value
    }

    fun setVoiceCarModeOnLaunchEnabled(context: Context, enabled: Boolean) {
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        appPrefsRef = prefs
        prefs.edit().putBoolean(KEY_VOICE_CAR_MODE_ON_LAUNCH, enabled).apply()
        _voiceCarModeOnLaunchFlow.value = enabled
        loaded = true
    }

    fun currentExpenseWhatsAppPhone(): String =
        _expenseWhatsAppPhoneFlow.value.trim().ifBlank { DEFAULT_EXPENSE_WHATSAPP_PHONE }

    fun getExpenseWhatsAppPhone(context: Context): String {
        ensureLoaded(context)
        return currentExpenseWhatsAppPhone()
    }

    fun setExpenseWhatsAppPhone(context: Context, phone: String) {
        val normalized = phone.trim().replace(" ", "").ifBlank { DEFAULT_EXPENSE_WHATSAPP_PHONE }
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        appPrefsRef = prefs
        prefs.edit().putString(KEY_EXPENSE_WHATSAPP_PHONE, normalized).apply()
        _expenseWhatsAppPhoneFlow.value = normalized
        loaded = true
    }

    fun currentExpenseWhatsAppIncludePriorDebt(): Boolean =
        _expenseWhatsAppIncludePriorDebtFlow.value

    fun isExpenseWhatsAppIncludePriorDebtEnabled(context: Context): Boolean {
        ensureLoaded(context)
        return _expenseWhatsAppIncludePriorDebtFlow.value
    }

    fun setExpenseWhatsAppIncludePriorDebtEnabled(context: Context, enabled: Boolean) {
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        appPrefsRef = prefs
        prefs.edit().putBoolean(KEY_EXPENSE_WHATSAPP_INCLUDE_PRIOR_DEBT, enabled).apply()
        _expenseWhatsAppIncludePriorDebtFlow.value = enabled
        loaded = true
    }

    fun currentExpenseWhatsAppSurplusMemoryEnabled(): Boolean =
        _expenseWhatsAppSurplusMemoryEnabledFlow.value

    fun isExpenseWhatsAppSurplusMemoryEnabled(context: Context): Boolean {
        ensureLoaded(context)
        return _expenseWhatsAppSurplusMemoryEnabledFlow.value
    }

    fun setExpenseWhatsAppSurplusMemoryEnabled(context: Context, enabled: Boolean) {
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        appPrefsRef = prefs
        prefs.edit().putBoolean(KEY_EXPENSE_WHATSAPP_SURPLUS_MEMORY_ENABLED, enabled).apply()
        _expenseWhatsAppSurplusMemoryEnabledFlow.value = enabled
        loaded = true
    }

    fun currentExpenseWhatsAppSavedSurplus(): Double =
        _expenseWhatsAppSavedSurplusFlow.value.takeIf { it >= 0.01 } ?: 0.0

    fun getExpenseWhatsAppSavedSurplus(context: Context): Double {
        ensureLoaded(context)
        return currentExpenseWhatsAppSavedSurplus()
    }

    fun setExpenseWhatsAppSavedSurplus(context: Context, amount: Double) {
        val clean = if (amount.isNaN() || amount.isInfinite() || amount < 0.01) {
            0.0
        } else {
            kotlin.math.round(amount * 100.0) / 100.0
        }
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        appPrefsRef = prefs
        prefs.edit()
            .putLong(KEY_EXPENSE_WHATSAPP_SAVED_SURPLUS, java.lang.Double.doubleToRawLongBits(clean))
            .apply()
        _expenseWhatsAppSavedSurplusFlow.value = clean
        loaded = true
    }

    fun clearExpenseWhatsAppSavedSurplus(context: Context) {
        setExpenseWhatsAppSavedSurplus(context, 0.0)
    }

    fun isAutoPayrollPlanDismissed(planId: String): Boolean {
        return planId.isNotBlank() && dismissedAutoPayrollIds.contains(planId)
    }

    fun markAutoPayrollPlanDismissed(planId: String) {
        if (planId.isBlank()) return
        dismissedAutoPayrollIds.add(planId)
        appPrefsRef?.edit()
            ?.putStringSet(KEY_DISMISSED_AUTO_PAYROLL_PLANS, HashSet(dismissedAutoPayrollIds))
            ?.apply()
    }

    fun clearAutoPayrollPlanDismissed(planId: String) {
        if (planId.isBlank()) return
        dismissedAutoPayrollIds.remove(planId)
        appPrefsRef?.edit()
            ?.putStringSet(KEY_DISMISSED_AUTO_PAYROLL_PLANS, HashSet(dismissedAutoPayrollIds))
            ?.apply()
    }

    fun currentTaxiFare(): Double = _taxiFareFlow.value.takeIf { it > 0.0 } ?: DEFAULT_TAXI_FARE

    fun getTaxiFare(context: Context): Double {
        ensureLoaded(context)
        return currentTaxiFare()
    }

    fun setTaxiFare(context: Context, amount: Double) {
        val clean = amount.coerceIn(1.0, 5000.0)
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        appPrefsRef = prefs
        prefs.edit().putLong(KEY_TAXI_FARE, java.lang.Double.doubleToRawLongBits(clean)).apply()
        _taxiFareFlow.value = clean
        loaded = true
    }

    fun getStopwatchConfig(context: Context): StopwatchAppearanceConfig {
        ensureLoaded(context)
        return _stopwatchConfigFlow.value
    }

    fun setStopwatchConfig(context: Context, config: StopwatchAppearanceConfig) {
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        appPrefsRef = prefs
        prefs.edit().putString(KEY_STOPWATCH_CONFIG, config.encode()).apply()
        _stopwatchConfigFlow.value = config
        loaded = true
    }

    fun resetStopwatchConfig(context: Context) {
        setStopwatchConfig(context, StopwatchAppearanceConfig())
    }

    fun loadLastNavigationState(context: Context, userId: String): LastNavigationState? {
        if (userId.isBlank()) return null
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        appPrefsRef = prefs
        val savedUserId = prefs.getString(KEY_LAST_NAV_USER_ID, null).orEmpty()
        if (savedUserId != userId) return null
        val savedTab = prefs.getString(KEY_LAST_NAV_TAB, null)?.trim().orEmpty()
        if (savedTab.isBlank()) return null
        val savedPrevTab = prefs.getString(KEY_LAST_NAV_PREV_TAB, null)?.trim().orEmpty()
        val savedPlanId = prefs.getString(KEY_LAST_NAV_PLAN_ID, null)?.trim()?.takeIf { it.isNotEmpty() }
        return LastNavigationState(
            tabName = savedTab,
            previousTabBeforeSettingsName = savedPrevTab,
            selectedPaymentPlanId = savedPlanId
        )
    }

    fun saveLastNavigationState(
        context: Context,
        userId: String,
        tabName: String,
        previousTabBeforeSettingsName: String,
        selectedPaymentPlanId: String?
    ) {
        if (userId.isBlank() || tabName.isBlank()) return
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        appPrefsRef = prefs
        val editor = prefs.edit()
            .putString(KEY_LAST_NAV_USER_ID, userId)
            .putString(KEY_LAST_NAV_TAB, tabName)
            .putString(KEY_LAST_NAV_PREV_TAB, previousTabBeforeSettingsName)
        if (!selectedPaymentPlanId.isNullOrBlank()) {
            editor.putString(KEY_LAST_NAV_PLAN_ID, selectedPaymentPlanId)
        } else {
            editor.remove(KEY_LAST_NAV_PLAN_ID)
        }
        editor.apply()
    }

    fun clearLastNavigationState(context: Context) {
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        appPrefsRef = prefs
        prefs.edit()
            .remove(KEY_LAST_NAV_USER_ID)
            .remove(KEY_LAST_NAV_TAB)
            .remove(KEY_LAST_NAV_PREV_TAB)
            .remove(KEY_LAST_NAV_PLAN_ID)
            .apply()
    }

    fun currentLongPressBurstEnabled(): Boolean = _longPressBurstEnabledFlow.value

    fun isLongPressBurstEnabled(context: Context): Boolean {
        ensureLoaded(context)
        return _longPressBurstEnabledFlow.value
    }

    fun setLongPressBurstEnabled(context: Context, enabled: Boolean) {
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        appPrefsRef = prefs
        prefs.edit().putBoolean(KEY_LONG_PRESS_BURST_ENABLED, enabled).apply()
        _longPressBurstEnabledFlow.value = enabled
        loaded = true
    }

    fun currentAguinaldoWeeklyPercent(): Double =
        _aguinaldoWeeklyPercentFlow.value.takeIf { it in 1.0..50.0 } ?: DEFAULT_AGUINALDO_WEEKLY_PERCENT

    fun getAguinaldoWeeklyPercent(context: Context): Double {
        ensureLoaded(context)
        return currentAguinaldoWeeklyPercent()
    }

    fun setAguinaldoWeeklyPercent(context: Context, percent: Double) {
        val clean = kotlin.math.round(percent.coerceIn(1.0, 50.0) * 10.0) / 10.0
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        appPrefsRef = prefs
        prefs.edit()
            .putLong(KEY_AGUINALDO_WEEKLY_PERCENT, java.lang.Double.doubleToRawLongBits(clean))
            .apply()
        _aguinaldoWeeklyPercentFlow.value = clean
        loaded = true
    }
}
