package com.example.assistant

import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.provider.Settings
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import com.example.R
import com.example.data.repository.LedgerRepository
import com.example.ui.components.QuickCommandFloatingPlaneService
import com.example.ui.viewmodel.LedgerDashboardData
import com.example.ui.viewmodel.LedgerViewModel
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull

/**
 * Curated collection of redesigned floating command icon styles selectable in Settings.
 * Default is [BOLT_COMMAND] ("Rayo Instantáneo").
 */
enum class QuickCommandFloatingIconStyle(
    val id: String,
    val title: String,
    val subtitle: String,
    val topColorHex: String,
    val bottomColorHex: String,
    val ringColorHex: String
) {
    BOLT_COMMAND(
        id = "BOLT_COMMAND",
        title = "Rayo Instantáneo",
        subtitle = "Comando rápido de alta visibilidad",
        topColorHex = "#6366F1",
        bottomColorHex = "#312E81",
        ringColorHex = "#A5B4FC"
    ),
    EMERALD_COIN(
        id = "EMERALD_COIN",
        title = "Moneda Esmeralda",
        subtitle = "Símbolo financiero de flujo y efectivo",
        topColorHex = "#10B981",
        bottomColorHex = "#064E3B",
        ringColorHex = "#6EE7B7"
    ),
    SMART_TERMINAL(
        id = "SMART_TERMINAL",
        title = "Terminal Smart",
        subtitle = "Consola moderna de comandos >_",
        topColorHex = "#0EA5E9",
        bottomColorHex = "#0F172A",
        ringColorHex = "#7DD3FC"
    ),
    GOLD_VAULT(
        id = "GOLD_VAULT",
        title = "Bóveda Dorada",
        subtitle = "Cartera ejecutiva para gastos y abonos",
        topColorHex = "#F59E0B",
        bottomColorHex = "#78350F",
        ringColorHex = "#FDE68A"
    ),
    DELTA_PULSE(
        id = "DELTA_PULSE",
        title = "Impulso Delta",
        subtitle = "Flecha aerodinámica minimalista",
        topColorHex = "#38BDF8",
        bottomColorHex = "#1E3A8A",
        ringColorHex = "#BAE6FD"
    ),
    CRIMSON_PEN(
        id = "CRIMSON_PEN",
        title = "Pluma de Registro",
        subtitle = "Anotación contable al instante",
        topColorHex = "#F43F5E",
        bottomColorHex = "#881337",
        ringColorHex = "#FDA4AF"
    );

    companion object {
        fun fromId(id: String?): QuickCommandFloatingIconStyle {
            return entries.firstOrNull { it.id == id } ?: BOLT_COMMAND
        }
    }
}

/**
 * Manages the system-wide floating Quick-Command icon state, icon style selection,
 * WindowManager overlay service lifecycle, and WhatsApp-compatible command execution.
 *
 * When the application is open in the foreground ([isAppInForeground] == true), the floating
 * icon is automatically hidden so it never clutters the app UI; when the user leaves the app,
 * it appears over other applications.
 */
object QuickCommandNotificationManager {

    private const val TAG = "QuickCommandFloatMgr"

    const val CHANNEL_ID = "quick_command_input_channel"
    const val OVERLAY_FGS_CHANNEL_ID = "quick_command_floating_plane_fgs_v1"
    const val NOTIFICATION_ID = 49021
    const val NOTIFICATION_ID_OVERLAY_FGS = 910_520

    const val ACTION_SUBMIT_COMMAND = "com.example.ACTION_QUICK_COMMAND_SUBMIT"
    const val ACTION_CLEAR_PREVIEW = "com.example.ACTION_QUICK_COMMAND_CLEAR"
    const val KEY_TEXT_REPLY = "key_quick_command_text_reply"

    private const val PREFS_NAME = "quick_command_notification_prefs"
    private const val KEY_ENABLED = "quick_command_bar_enabled"
    private const val KEY_ICON_STYLE = "floating_command_icon_style"
    private const val KEY_OFFSET_X = "floating_plane_offset_x"
    private const val KEY_OFFSET_Y = "floating_plane_offset_y"
    private const val KEY_SYS_WINDOW_X = "floating_plane_sys_window_x"
    private const val KEY_SYS_WINDOW_Y = "floating_plane_sys_window_y"
    private const val KEY_LAST_COMMAND = "last_command_text"
    private const val KEY_LAST_REPLY = "last_reply_text"
    private const val KEY_LAST_TIMESTAMP = "last_command_timestamp"
    private const val KEY_LAST_WAS_SUCCESS = "last_was_success"

    private val mainHandler = Handler(Looper.getMainLooper())

    private val _enabledFlow = MutableStateFlow(false)
    val enabledFlow: StateFlow<Boolean> = _enabledFlow.asStateFlow()

    private val _selectedIconStyleFlow = MutableStateFlow(QuickCommandFloatingIconStyle.BOLT_COMMAND)
    val selectedIconStyleFlow: StateFlow<QuickCommandFloatingIconStyle> = _selectedIconStyleFlow.asStateFlow()

    private val _expandedFlow = MutableStateFlow(false)
    val expandedFlow: StateFlow<Boolean> = _expandedFlow.asStateFlow()

    private val _offsetXFlow = MutableStateFlow(0f)
    val offsetXFlow: StateFlow<Float> = _offsetXFlow.asStateFlow()

    private val _offsetYFlow = MutableStateFlow(0f)
    val offsetYFlow: StateFlow<Float> = _offsetYFlow.asStateFlow()

    private val _systemOverlayAttachedFlow = MutableStateFlow(false)
    val systemOverlayAttachedFlow: StateFlow<Boolean> = _systemOverlayAttachedFlow.asStateFlow()

    private val _hasSystemOverlayPermissionFlow = MutableStateFlow(false)
    val hasSystemOverlayPermissionFlow: StateFlow<Boolean> = _hasSystemOverlayPermissionFlow.asStateFlow()

    @Volatile
    var isAppInForeground: Boolean = false
        private set

    @Volatile
    var isTemporarilyDismissedUntilScreenOn: Boolean = false
        private set

    @Volatile
    internal var systemWindowX: Int = Int.MIN_VALUE

    @Volatile
    internal var systemWindowY: Int = Int.MIN_VALUE

    @Volatile
    private var initialized = false

    private fun getPrefs(context: Context) =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun canDrawSystemOverlay(context: Context): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            Settings.canDrawOverlays(context.applicationContext)
        } else {
            true
        }
    }

    fun refreshOverlayPermissionState(context: Context): Boolean {
        val granted = canDrawSystemOverlay(context)
        _hasSystemOverlayPermissionFlow.value = granted
        return granted
    }

    fun requestSystemOverlayPermission(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M && !Settings.canDrawOverlays(context)) {
            try {
                val intent = Intent(
                    Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                    Uri.parse("package:${context.packageName}")
                ).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                context.startActivity(intent)
            } catch (_: Throwable) {
                try {
                    val fallback = Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION).apply {
                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    }
                    context.startActivity(fallback)
                } catch (_: Throwable) {
                }
            }
        }
    }

    internal fun setSystemOverlayAttached(attached: Boolean) {
        _systemOverlayAttachedFlow.value = attached
    }

    fun getSelectedIconStyle(context: Context): QuickCommandFloatingIconStyle {
        val styleId = getPrefs(context).getString(KEY_ICON_STYLE, QuickCommandFloatingIconStyle.BOLT_COMMAND.id)
        val style = QuickCommandFloatingIconStyle.fromId(styleId)
        if (_selectedIconStyleFlow.value != style) {
            _selectedIconStyleFlow.value = style
        }
        return style
    }

    fun setSelectedIconStyle(context: Context, style: QuickCommandFloatingIconStyle) {
        val appCtx = context.applicationContext
        getPrefs(appCtx).edit().putString(KEY_ICON_STYLE, style.id).apply()
        _selectedIconStyleFlow.value = style
        mainHandler.post {
            QuickCommandFloatingPlaneService.invalidateActiveOverlayIcon()
        }
    }

    /**
     * Called by MainActivity.onResume(true) and MainActivity.onPause(false).
     * When the app is open in the foreground, the floating icon is hidden;
     * when the user exits/minimizes the app, the floating icon appears over other apps.
     */
    fun setAppForegroundState(context: Context, inForeground: Boolean) {
        val appCtx = context.applicationContext
        isAppInForeground = inForeground
        syncSystemOverlayService(appCtx)
    }

    fun isEnabled(context: Context): Boolean {
        val appCtx = context.applicationContext
        val prefs = getPrefs(appCtx)
        val value = prefs.getBoolean(KEY_ENABLED, false)
        val style = QuickCommandFloatingIconStyle.fromId(
            prefs.getString(KEY_ICON_STYLE, QuickCommandFloatingIconStyle.BOLT_COMMAND.id)
        )
        if (!initialized || _enabledFlow.value != value || _selectedIconStyleFlow.value != style) {
            initialized = true
            _enabledFlow.value = value
            _selectedIconStyleFlow.value = style
            _offsetXFlow.value = prefs.getFloat(KEY_OFFSET_X, 0f)
            _offsetYFlow.value = prefs.getFloat(KEY_OFFSET_Y, 0f)
            if (systemWindowX == Int.MIN_VALUE) {
                systemWindowX = prefs.getInt(KEY_SYS_WINDOW_X, Int.MIN_VALUE)
            }
            if (systemWindowY == Int.MIN_VALUE) {
                systemWindowY = prefs.getInt(KEY_SYS_WINDOW_Y, Int.MIN_VALUE)
            }
        }
        refreshOverlayPermissionState(appCtx)
        return value
    }

    fun setEnabled(context: Context, enabled: Boolean) {
        val appCtx = context.applicationContext
        getPrefs(appCtx).edit().putBoolean(KEY_ENABLED, enabled).apply()
        initialized = true
        _enabledFlow.value = enabled
        isTemporarilyDismissedUntilScreenOn = false
        if (!enabled) {
            _expandedFlow.value = false
        }
        cancelNotification(appCtx)
        syncSystemOverlayService(appCtx)
    }

    fun dismissTemporarilyUntilScreenOn(context: Context) {
        val appCtx = context.applicationContext
        isTemporarilyDismissedUntilScreenOn = true
        _expandedFlow.value = false
        mainHandler.post {
            QuickCommandFloatingPlaneService.detachGlobalWindowOverlay()
        }
    }

    fun restoreAfterScreenOn(context: Context) {
        if (!isTemporarilyDismissedUntilScreenOn) return
        val appCtx = context.applicationContext
        isTemporarilyDismissedUntilScreenOn = false
        syncSystemOverlayService(appCtx)
    }

    fun setExpanded(expanded: Boolean) {
        _expandedFlow.value = expanded
        if (expanded) {
            mainHandler.post {
                QuickCommandFloatingPlaneService.expandOverlayFromExternalRequest()
            }
        }
    }

    fun expandFloatingBar(context: Context) {
        val appCtx = context.applicationContext
        if (!isEnabled(appCtx)) {
            setEnabled(appCtx, true)
        } else {
            syncSystemOverlayService(appCtx)
        }
    }

    fun updateFloatingOffset(context: Context, newOffsetX: Float, newOffsetY: Float) {
        _offsetXFlow.value = newOffsetX
        _offsetYFlow.value = newOffsetY
        getPrefs(context).edit()
            .putFloat(KEY_OFFSET_X, newOffsetX)
            .putFloat(KEY_OFFSET_Y, newOffsetY)
            .apply()
    }

    internal fun saveSystemWindowPosition(context: Context, x: Int, y: Int) {
        systemWindowX = x
        systemWindowY = y
        getPrefs(context).edit()
            .putInt(KEY_SYS_WINDOW_X, x)
            .putInt(KEY_SYS_WINDOW_Y, y)
            .apply()
    }

    fun resetFloatingPosition(context: Context) {
        val appCtx = context.applicationContext
        updateFloatingOffset(appCtx, 0f, 0f)
        systemWindowX = Int.MIN_VALUE
        systemWindowY = Int.MIN_VALUE
        getPrefs(appCtx).edit()
            .remove(KEY_SYS_WINDOW_X)
            .remove(KEY_SYS_WINDOW_Y)
            .apply()
        mainHandler.post {
            QuickCommandFloatingPlaneService.resetOverlayPositionToDefault(appCtx)
        }
    }

    fun syncSystemOverlayService(context: Context) {
        val appCtx = context.applicationContext
        val enabled = isEnabled(appCtx)
        val canDraw = refreshOverlayPermissionState(appCtx)

        if (!enabled || !canDraw) {
            mainHandler.post {
                QuickCommandFloatingPlaneService.detachGlobalWindowOverlay()
            }
            try {
                val stopIntent = Intent(appCtx, QuickCommandFloatingPlaneService::class.java)
                appCtx.stopService(stopIntent)
            } catch (_: Throwable) {
            }
            return
        }

        // When the app is open in the foreground or temporarily dismissed until next screen-on,
        // keep the floating overlay hidden; otherwise attach/show it over other apps.
        if (isAppInForeground || isTemporarilyDismissedUntilScreenOn) {
            mainHandler.post {
                QuickCommandFloatingPlaneService.detachGlobalWindowOverlay()
            }
        } else {
            mainHandler.post {
                QuickCommandFloatingPlaneService.attachGlobalWindowOverlayIfPermitted(appCtx)
            }
        }

        try {
            val serviceIntent = Intent(appCtx, QuickCommandFloatingPlaneService::class.java).apply {
                action = QuickCommandFloatingPlaneService.ACTION_SHOW_OR_UPDATE_PLANE_OVERLAY
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                appCtx.startForegroundService(serviceIntent)
            } else {
                appCtx.startService(serviceIntent)
            }
        } catch (_: Throwable) {
        }
    }

    fun syncNotificationWithPreference(context: Context) {
        val appCtx = context.applicationContext
        cancelNotification(appCtx)
        syncSystemOverlayService(appCtx)
    }

    fun cancelNotification(context: Context) {
        try {
            NotificationManagerCompat.from(context.applicationContext).cancel(NOTIFICATION_ID)
        } catch (e: Exception) {
            Log.w(TAG, "Failed to cancel legacy quick command notification", e)
        }
    }

    fun clearHistoryPreview(context: Context) {
        val appCtx = context.applicationContext
        getPrefs(appCtx).edit()
            .remove(KEY_LAST_COMMAND)
            .remove(KEY_LAST_REPLY)
            .remove(KEY_LAST_TIMESTAMP)
            .remove(KEY_LAST_WAS_SUCCESS)
            .apply()
    }

    fun ensureNotificationChannel(context: Context) {
        cancelNotification(context)
        ensureOverlayForegroundChannel(context)
    }

    internal fun ensureOverlayForegroundChannel(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val nm = context.applicationContext.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
                ?: return
            val channel = NotificationChannel(
                OVERLAY_FGS_CHANNEL_ID,
                "Botón Flotante de Comandos",
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = "Mantiene el icono flotante de comandos visible sobre otras aplicaciones."
                setShowBadge(false)
                setSound(null, null)
                enableVibration(false)
                lockscreenVisibility = NotificationCompat.VISIBILITY_PUBLIC
            }
            nm.createNotificationChannel(channel)
        }
    }

    fun hasNotificationPermission(context: Context): Boolean = true

    fun showReadyNotification(context: Context) {
        cancelNotification(context)
        if (!isEnabled(context)) {
            setEnabled(context, true)
        } else {
            syncSystemOverlayService(context)
        }
    }

    /**
     * Executes a command submitted from the floating expandable command bar using the exact same
     * rules as the WhatsApp Assistant, persists it to history, and returns the [CommandExecutionResult]
     * for the registration completion animation before contracting back into the floating icon.
     */
    suspend fun executeCommandDirect(
        context: Context,
        rawCommandText: String
    ): CommandExecutionResult = withContext(Dispatchers.IO) {
        val appCtx = context.applicationContext
        val cleanedText = rawCommandText.trim()
        if (cleanedText.isBlank()) {
            return@withContext CommandExecutionResult(
                replyText = "Escribe un comando válido.",
                isError = true
            )
        }

        val now = System.currentTimeMillis()
        val uid = Firebase.auth.currentUser?.uid
        if (uid.isNullOrBlank()) {
            val errorReply = "⚠️ Inicia sesión en la app para guardar registros."
            saveLastOutcome(appCtx, cleanedText, errorReply, now, success = false)
            return@withContext CommandExecutionResult(
                replyText = errorReply,
                isError = true
            )
        }

        val config = WhatsAppAssistantStorage.loadConfig(appCtx)

        val execResult = try {
            val dbId = appCtx.getString(R.string.firestore_database_id)
            val db = FirebaseFirestore.getInstance(dbId)
            LedgerRepository.enableOfflinePersistenceSafely(db)
            val repo = LedgerRepository(db)
            val processor = WhatsAppCommandProcessor(repo, uid, appCtx)

            val txs = withTimeoutOrNull(3000L) { repo.observeTransactions(uid).first() }.orEmpty()
            val posList = withTimeoutOrNull(2500L) { repo.observePointsOfSale(uid).first() }.orEmpty()
            val prodList = withTimeoutOrNull(2500L) { repo.observeInvestmentProducts(uid).first() }.orEmpty()
            val catList = withTimeoutOrNull(2500L) { repo.observeCategories(uid).first() }.orEmpty()
            val rawPlans = withTimeoutOrNull(2500L) { repo.observePaymentPlans(uid).first() }.orEmpty()
            val rawContribs = withTimeoutOrNull(2500L) { repo.observePaymentContributions(uid).first() }.orEmpty()

            val planUiModels = LedgerViewModel.buildPaymentPlanUiModels(
                plans = rawPlans,
                contributions = rawContribs,
                todayMillis = now
            )
            val activeListPlans = planUiModels.filter { !it.isMarkedAsPaid }
            val planWeekGroups = LedgerViewModel.groupPaymentPlansByWeekNearestFirst(
                plans = activeListPlans,
                todayMillis = now
            )
            val snapshotData = LedgerDashboardData(
                allTransactions = txs,
                incomeTransactions = txs.filter { it.type == "INCOME" },
                expenseTransactions = txs.filter { it.type == "EXPENSE" },
                pointsOfSale = posList,
                investmentProducts = prodList,
                categories = catList,
                paymentPlans = planUiModels,
                paymentPlanWeekGroups = planWeekGroups,
                completedPaymentPlans = planUiModels.filter { it.isMarkedAsPaid },
                todayTotalSuggestedContribution = activeListPlans
                    .filter { !it.isCompleted && it.hasStartedCycle }
                    .sumOf { it.todayPromptAmount },
                todayTotalContributed = planUiModels.sumOf { it.todayContributedAmount }
            )

            processor.processIncomingMessage(
                rawMessage = cleanedText,
                dashboardData = snapshotData,
                config = config,
                nowMillis = now
            )
        } catch (e: Exception) {
            Log.w(TAG, "Error executing quick command from floating bar", e)
            CommandExecutionResult(
                replyText = "⚠️ No se pudo procesar: ${e.localizedMessage ?: "Error inesperado"}",
                isError = true
            )
        }

        // Persist in Assistant history so commands sent from the floating button stay traceable
        try {
            val currentMessages = WhatsAppAssistantStorage.loadMessages(appCtx, uid).toMutableList()
            currentMessages.add(
                AssistantChatMessage(
                    senderPhone = "Botón Flotante",
                    senderName = "Comando Rápido",
                    isFromUser = true,
                    text = cleanedText,
                    timestampMillis = now
                )
            )
            currentMessages.add(
                AssistantChatMessage(
                    senderPhone = config.businessPhoneNumber,
                    senderName = "Comando Rápido",
                    isFromUser = false,
                    text = execResult.replyText,
                    timestampMillis = System.currentTimeMillis(),
                    actionBadges = execResult.actionBadges,
                    isError = execResult.isError
                )
            )
            WhatsAppAssistantStorage.saveMessages(appCtx, uid, currentMessages)
        } catch (e: Exception) {
            Log.w(TAG, "Could not save quick command message history", e)
        }

        val singleLineFeedback = buildSingleLineBoxFeedback(execResult)
        val finishedAt = System.currentTimeMillis()
        saveLastOutcome(appCtx, cleanedText, singleLineFeedback, finishedAt, success = !execResult.isError)

        if (!execResult.isError) {
            triggerSuccessHaptic(appCtx)
        }

        execResult
    }

    suspend fun handleIncomingNotificationCommand(
        context: Context,
        rawCommandText: String
    ) {
        executeCommandDirect(context, rawCommandText)
    }

    fun resolveSuccessAnimatedTitle(result: CommandExecutionResult): String {
        val badgesJoined = result.actionBadges.joinToString(" ").lowercase()
        val replyLower = result.replyText.lowercase()
        return when {
            badgesJoined.contains("gasto") || replyLower.contains("gasto") -> "¡Gasto registrado!"
            badgesJoined.contains("venta") || badgesJoined.contains("ingreso") || replyLower.contains("venta") -> "¡Ingreso registrado!"
            badgesJoined.contains("aporte") || badgesJoined.contains("plan") -> "¡Abono registrado!"
            badgesJoined.contains("pagado") -> "¡Marcado como pagado!"
            else -> "¡Registro completado!"
        }
    }

    fun buildSingleLineBoxFeedback(result: CommandExecutionResult): String {
        val cleanLines = result.replyText
            .replace("*", "")
            .lines()
            .map { it.trim() }
            .filter { it.isNotBlank() }
        val firstLine = cleanLines.firstOrNull().orEmpty()
        val secondLine = cleanLines.getOrNull(1).orEmpty()
        val combined = if (secondLine.isNotBlank() && firstLine.length < 42) {
            "$firstLine · $secondLine"
        } else {
            firstLine
        }
        return if (combined.length <= 75) combined else combined.take(72) + "..."
    }

    private fun saveLastOutcome(
        context: Context,
        command: String,
        reply: String,
        timestampMillis: Long,
        success: Boolean
    ) {
        getPrefs(context).edit()
            .putString(KEY_LAST_COMMAND, command)
            .putString(KEY_LAST_REPLY, reply)
            .putLong(KEY_LAST_TIMESTAMP, timestampMillis)
            .putBoolean(KEY_LAST_WAS_SUCCESS, success)
            .apply()
    }

    private fun triggerSuccessHaptic(context: Context) {
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                val vm = context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager
                vm?.defaultVibrator?.vibrate(
                    VibrationEffect.createOneShot(45L, VibrationEffect.DEFAULT_AMPLITUDE)
                )
            } else {
                @Suppress("DEPRECATION")
                val vibrator = context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    vibrator?.vibrate(
                        VibrationEffect.createOneShot(45L, VibrationEffect.DEFAULT_AMPLITUDE)
                    )
                } else {
                    @Suppress("DEPRECATION")
                    vibrator?.vibrate(45L)
                }
            }
        } catch (_: Exception) {
        }
    }
}
