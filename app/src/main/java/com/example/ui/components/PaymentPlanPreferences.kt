package com.example.ui.components

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Controls which payment plans are included in the "Total a aportar hoy" sum.
 */
enum class DailyReserveScope(
    val storageKey: String,
    val title: String,
    val badgeLabel: String,
    val description: String
) {
    VISIBLE_TWO_WEEKS(
        storageKey = "visible_two_weeks",
        title = "2 semanas visibles (primer plano)",
        badgeLabel = "2 semanas visibles",
        description = "Incluye las aportaciones de la semana actual y la siguiente visibles en primer plano."
    ),
    CURRENT_WEEK_ONLY(
        storageKey = "current_week_only",
        title = "Solo semana en curso",
        badgeLabel = "Solo semana actual",
        description = "Suma únicamente las aportaciones de cuentas que vencen en la semana actual (y vencidas)."
    );

    companion object {
        fun fromStorageKey(key: String?): DailyReserveScope {
            return entries.firstOrNull { it.storageKey == key } ?: VISIBLE_TWO_WEEKS
        }
    }
}

/**
 * Selectable visual highlight themes for overdue payment plans.
 */
enum class OverdueHighlightPalette(
    val storageKey: String,
    val title: String,
    val subtitle: String
) {
    CRIMSON_PULSE(
        storageKey = "crimson_pulse",
        title = "Carmesí Vivo",
        subtitle = "Rojo rubí vibrante de alto contraste"
    ),
    AMBER_WARNING(
        storageKey = "amber_warning",
        title = "Ámbar Eléctrico",
        subtitle = "Dorado cálido de alerta limpia"
    ),
    VIVID_MAGENTA(
        storageKey = "vivid_magenta",
        title = "Magenta Neón",
        subtitle = "Rosa fucsia moderno e inconfundible"
    ),
    BLAZE_ORANGE(
        storageKey = "blaze_orange",
        title = "Naranja Fuego",
        subtitle = "Naranja intenso energético"
    ),
    VIOLET_URGENT(
        storageKey = "violet_urgent",
        title = "Violeta Alerta",
        subtitle = "Púrpura ejecutivo elegante y visible"
    );

    companion object {
        fun fromStorageKey(key: String?): OverdueHighlightPalette {
            return entries.firstOrNull { it.storageKey == key } ?: CRIMSON_PULSE
        }
    }
}

/**
 * Persists client-only UI preferences for the Payment Plans ("Pagos") section.
 */
object PaymentPlanPreferences {
    private const val PREFS_NAME = "payment_plan_ui_prefs"
    private const val KEY_SHOW_TRAFFIC_LIGHT_CHART = "show_traffic_light_chart"
    private const val KEY_DAILY_RESERVE_SCOPE = "daily_reserve_scope"
    private const val KEY_OVERDUE_PALETTE = "overdue_highlight_palette"

    private val _showTrafficLightChartFlow = MutableStateFlow(true)
    val showTrafficLightChartFlow: StateFlow<Boolean> = _showTrafficLightChartFlow.asStateFlow()

    private val _dailyReserveScopeFlow = MutableStateFlow(DailyReserveScope.VISIBLE_TWO_WEEKS)
    val dailyReserveScopeFlow: StateFlow<DailyReserveScope> = _dailyReserveScopeFlow.asStateFlow()

    private val _overduePaletteFlow = MutableStateFlow(OverdueHighlightPalette.CRIMSON_PULSE)
    val overduePaletteFlow: StateFlow<OverdueHighlightPalette> = _overduePaletteFlow.asStateFlow()

    @Volatile
    private var initialized = false

    fun ensureLoaded(context: Context) {
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val trafficLight = prefs.getBoolean(KEY_SHOW_TRAFFIC_LIGHT_CHART, true)
        val scope = DailyReserveScope.fromStorageKey(prefs.getString(KEY_DAILY_RESERVE_SCOPE, null))
        val palette = OverdueHighlightPalette.fromStorageKey(prefs.getString(KEY_OVERDUE_PALETTE, null))
        initialized = true
        if (_showTrafficLightChartFlow.value != trafficLight) {
            _showTrafficLightChartFlow.value = trafficLight
        }
        if (_dailyReserveScopeFlow.value != scope) {
            _dailyReserveScopeFlow.value = scope
        }
        if (_overduePaletteFlow.value != palette) {
            _overduePaletteFlow.value = palette
        }
    }

    fun isTrafficLightChartEnabled(context: Context): Boolean {
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val value = prefs.getBoolean(KEY_SHOW_TRAFFIC_LIGHT_CHART, true)
        if (!initialized || _showTrafficLightChartFlow.value != value) {
            initialized = true
            _showTrafficLightChartFlow.value = value
        }
        return value
    }

    fun setTrafficLightChartEnabled(context: Context, enabled: Boolean) {
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit().putBoolean(KEY_SHOW_TRAFFIC_LIGHT_CHART, enabled).apply()
        initialized = true
        _showTrafficLightChartFlow.value = enabled
    }

    fun getDailyReserveScope(context: Context): DailyReserveScope {
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val scope = DailyReserveScope.fromStorageKey(prefs.getString(KEY_DAILY_RESERVE_SCOPE, null))
        if (!initialized || _dailyReserveScopeFlow.value != scope) {
            initialized = true
            _dailyReserveScopeFlow.value = scope
        }
        return scope
    }

    fun setDailyReserveScope(context: Context, scope: DailyReserveScope) {
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit().putString(KEY_DAILY_RESERVE_SCOPE, scope.storageKey).apply()
        initialized = true
        _dailyReserveScopeFlow.value = scope
    }

    fun getOverduePalette(context: Context): OverdueHighlightPalette {
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val palette = OverdueHighlightPalette.fromStorageKey(prefs.getString(KEY_OVERDUE_PALETTE, null))
        if (!initialized || _overduePaletteFlow.value != palette) {
            initialized = true
            _overduePaletteFlow.value = palette
        }
        return palette
    }

    fun setOverduePalette(context: Context, palette: OverdueHighlightPalette) {
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit().putString(KEY_OVERDUE_PALETTE, palette.storageKey).apply()
        initialized = true
        _overduePaletteFlow.value = palette
    }
}
