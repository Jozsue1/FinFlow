package com.example.ui.components

import android.app.AlarmManager
import android.app.KeyguardManager
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.graphics.Canvas as AndroidCanvas
import android.graphics.Color as AndroidColor
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path as AndroidPath
import android.graphics.PixelFormat
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.media.Ringtone
import android.media.RingtoneManager
import android.net.Uri
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.PowerManager
import android.os.SystemClock
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.provider.Settings
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.ViewConfiguration
import android.view.WindowManager
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.LocalFireDepartment
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.VolumeOff
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.zIndex
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import com.example.MainActivity
import com.example.reminders.PaymentPlanReminderReceiver
import com.example.ui.theme.JetBrainsMonoFamily
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Locale
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.hypot
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Safe float clamping helper that never throws IllegalArgumentException even when maxVal < minVal.
 */
private fun Float.safeClamp(minVal: Float, maxVal: Float): Float {
    if (this.isNaN() || minVal.isNaN() || maxVal.isNaN()) return 0f
    return if (maxVal <= minVal) minVal else this.coerceIn(minVal, maxVal)
}

/**
 * High-efficiency, non-blocking singleton controller for the Production Stopwatch-Timer Pill.
 * Counts UP from 00:00 to [targetMinutes]:00 (1..15 min), firing:
 *  - Alert 1 at 05:00 elapsed (first 5 minutes mark, when target > 5 min)
 *  - Alert 2 when reaching total [targetMinutes] duration.
 *
 * Also manages a system-wide floating overlay (`WindowManager` + `TYPE_APPLICATION_OVERLAY` via
 * [ProductionFloatingTimerService]) so the floating stopwatch stays visible and freely movable
 * across the entire phone (Home screen and any other app).
 */
object ProductionFireTimerManager {
    private const val FIVE_MINUTES_MILLIS = 5 * 60_000L

    const val ACTION_PRODUCTION_TIMER_ALERT = "com.example.ACTION_PRODUCTION_TIMER_ALERT"
    const val EXTRA_TIMER_ALERT_TYPE = "extra_timer_alert_type"
    const val EXTRA_TIMER_TARGET_MINUTES = "extra_timer_target_minutes"
    const val EXTRA_TIMER_SESSION_ID = "extra_timer_session_id"

    const val ALERT_TYPE_FIVE_MIN = "FIVE_MIN"
    const val ALERT_TYPE_COMPLETED = "COMPLETED"

    private const val TIMER_CHANNEL_ID = "production_fire_timer_alerts_v2"
    internal const val OVERLAY_FGS_CHANNEL_ID = "production_floating_timer_service_v1"
    internal const val NOTIFICATION_ID_OVERLAY_FGS = 910_500
    private const val NOTIFICATION_ID_FIVE_MIN = 910_501
    private const val NOTIFICATION_ID_COMPLETED = 910_502
    private const val ALARM_REQ_CODE_FIVE_MIN = 810_501
    private const val ALARM_REQ_CODE_COMPLETED = 810_502

    private val mainHandler = Handler(Looper.getMainLooper())
    private val timerScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val audioScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var tickerJob: Job? = null
    private var completionAlarmJob: Job? = null

    @Volatile
    private var appContext: Context? = null

    @Volatile
    private var activeRingtone: Ringtone? = null

    @Volatile
    private var activeSessionId: Long = 0L

    private val notifiedSessionAlerts = java.util.Collections.synchronizedSet(HashSet<String>())

    var isPillVisible by mutableStateOf(false)
        private set

    val isTimerActive: Boolean
        get() = isPillVisible && activeSessionId != 0L && (isRunning || isCompleted || baseAccumulatedMillis >= 0L)

    var isSystemOverlayAttached by mutableStateOf(false)
        internal set

    var hasSystemOverlayPermission by mutableStateOf(false)
        private set

    var isSelectorModalOpen by mutableStateOf(false)
        private set

    var isRunning by mutableStateOf(false)
        private set

    var isCompleted by mutableStateOf(false)
        private set

    var targetMinutes by mutableIntStateOf(15)
        private set

    // Updated only when the integer second changes (1 Hz) to avoid UI recomposition storms
    var elapsedSeconds by mutableIntStateOf(0)
        private set

    // Updated at 4 Hz (250ms) and read inside the Canvas draw phase / system overlay view
    var progressFraction by mutableFloatStateOf(0f)
        private set

    var isMuted by mutableStateOf(false)
        private set

    var firstAlertTriggered by mutableStateOf(false)
        private set

    var secondAlertTriggered by mutableStateOf(false)
        private set

    var activeAlertBanner by mutableStateOf<String?>(null)
        private set

    // Shared drag offset so user can reposition the floating pill anywhere on screen
    var pillOffsetX by mutableFloatStateOf(0f)
    var pillOffsetY by mutableFloatStateOf(0f)

    // System WindowManager position (in screen pixels from top-start)
    @Volatile
    internal var systemWindowX: Int = Int.MIN_VALUE

    @Volatile
    internal var systemWindowY: Int = Int.MIN_VALUE

    @Volatile
    private var systemOverlayViewRef: ProductionSystemOverlayPillView? = null

    @Volatile
    private var baseAccumulatedMillis: Long = 0L

    @Volatile
    private var lastStartRealtimeMillis: Long = 0L

    val targetDurationMillis: Long
        get() = targetMinutes.coerceIn(1, 15) * 60_000L

    @Volatile
    private var isAppInForeground: Boolean = true

    fun attachContext(context: Context) {
        val app = context.applicationContext
        AppOperationalPreferences.ensureLoaded(app)
        if (appContext == null) {
            appContext = app
            ensureTimerNotificationChannel(app)
            ensureOverlayForegroundChannel(app)
        }
        refreshOverlayPermissionState(app)
        if (!isTimerActive) {
            mainHandler.post {
                ProductionFloatingTimerService.detachGlobalWindowOverlay()
            }
        }
    }

    fun refreshOverlayAppearance() {
        val view = systemOverlayViewRef ?: return
        mainHandler.post {
            view.refreshAppearanceMetrics()
            view.requestLayout()
            view.invalidate()
        }
    }

    fun canDrawSystemOverlay(context: Context? = appContext): Boolean {
        val ctx = context ?: appContext ?: return false
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            Settings.canDrawOverlays(ctx)
        } else {
            true
        }
    }

    fun refreshOverlayPermissionState(context: Context? = appContext): Boolean {
        val granted = canDrawSystemOverlay(context)
        hasSystemOverlayPermission = granted
        return granted
    }

    fun requestSystemOverlayPermission(context: Context) {
        attachContext(context)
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

    fun setAppForegroundState(inForeground: Boolean) {
        isAppInForeground = inForeground
        val ctx = appContext
        if (inForeground && ctx != null) {
            val granted = refreshOverlayPermissionState(ctx)
            if (isTimerActive && granted && !isSystemOverlayAttached) {
                syncSystemOverlayService()
            } else if (!isTimerActive) {
                mainHandler.post {
                    ProductionFloatingTimerService.detachGlobalWindowOverlay()
                }
            }
        }
    }

    internal fun registerSystemOverlayView(view: ProductionSystemOverlayPillView?) {
        systemOverlayViewRef = view
        isSystemOverlayAttached = (view != null)
        view?.postInvalidateOnAnimation()
    }

    private fun invalidateSystemOverlayView() {
        val view = systemOverlayViewRef ?: return
        if (Looper.myLooper() == Looper.getMainLooper()) {
            view.invalidate()
        } else {
            view.postInvalidate()
        }
    }

    internal fun syncSystemOverlayService() {
        val ctx = appContext ?: return
        val canDraw = refreshOverlayPermissionState(ctx)
        if (isTimerActive && canDraw) {
            mainHandler.post {
                ProductionFloatingTimerService.attachGlobalWindowOverlayIfPermitted(ctx)
                invalidateSystemOverlayView()
            }
            try {
                val serviceIntent = Intent(ctx, ProductionFloatingTimerService::class.java).apply {
                    action = ProductionFloatingTimerService.ACTION_SHOW_OR_UPDATE_OVERLAY
                }
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    ctx.startForegroundService(serviceIntent)
                } else {
                    ctx.startService(serviceIntent)
                }
            } catch (_: Throwable) {
            }
        } else {
            mainHandler.post {
                ProductionFloatingTimerService.detachGlobalWindowOverlay()
            }
            try {
                val stopIntent = Intent(ctx, ProductionFloatingTimerService::class.java)
                ctx.stopService(stopIntent)
            } catch (_: Throwable) {
            }
        }
    }

    /**
     * Returns true ONLY when FinFlow is actively open in the foreground AND the phone screen
     * is interactive and unlocked. If the user is in another app or the phone is locked, returns false.
     */
    private fun isAppOpenAndUnlocked(context: Context?): Boolean {
        if (!isAppInForeground || context == null) return false
        return try {
            val powerManager = context.getSystemService(Context.POWER_SERVICE) as? PowerManager
            val isScreenInteractive = powerManager?.isInteractive != false
            val keyguardManager = context.getSystemService(Context.KEYGUARD_SERVICE) as? KeyguardManager
            val isDeviceLocked = keyguardManager?.isKeyguardLocked == true
            isScreenInteractive && !isDeviceLocked
        } catch (_: Throwable) {
            isAppInForeground
        }
    }

    fun openSelectorModal() {
        isSelectorModalOpen = true
    }

    fun openSelectorModalFromSystemOverlay() {
        dismissAlertBanner()
        val ctx = appContext
        if (isAppInForeground) {
            isSelectorModalOpen = true
        } else if (ctx != null) {
            isSelectorModalOpen = true
            try {
                val openAppIntent = Intent(ctx, MainActivity::class.java).apply {
                    flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
                    putExtra("OPEN_TAB", "PRODUCTION")
                }
                ctx.startActivity(openAppIntent)
            } catch (_: Throwable) {
            }
        }
    }

    fun closeSelectorModal() {
        isSelectorModalOpen = false
    }

    fun toggleMute() {
        isMuted = !isMuted
        if (isMuted) {
            stopActiveSoundAndVibration()
        }
        invalidateSystemOverlayView()
    }

    fun dismissAlertBanner() {
        activeAlertBanner = null
        stopActiveSoundAndVibration()
        invalidateSystemOverlayView()
        val view = systemOverlayViewRef
        if (view != null) {
            mainHandler.post { view.requestLayout() }
        }
    }

    fun startNewTimer(minutes: Int) {
        val clamped = minutes.coerceIn(1, 15)
        tickerJob?.cancel()
        stopActiveSoundAndVibration()
        cancelScheduledSystemAlarms()
        cancelSystemTimerNotifications()

        activeSessionId = SystemClock.elapsedRealtime()
        notifiedSessionAlerts.clear()

        targetMinutes = clamped
        baseAccumulatedMillis = 0L
        lastStartRealtimeMillis = SystemClock.elapsedRealtime()
        elapsedSeconds = 0
        progressFraction = 0f
        firstAlertTriggered = false
        secondAlertTriggered = false
        isCompleted = false
        activeAlertBanner = null
        isSelectorModalOpen = false
        isPillVisible = true
        isRunning = true

        syncSystemOverlayService()
        scheduleSystemAlarmsForRemainingTime(currentElapsedMs = 0L, targetTotalMs = clamped * 60_000L)
        startTickerLoop()
        invalidateSystemOverlayView()
    }

    fun togglePauseResume() {
        if (isCompleted) {
            resetTimerAndStart()
            return
        }
        if (isRunning) {
            pauseTimer()
        } else {
            resumeTimer()
        }
    }

    fun pauseTimer() {
        if (!isRunning) return
        val now = SystemClock.elapsedRealtime()
        baseAccumulatedMillis = (baseAccumulatedMillis + (now - lastStartRealtimeMillis))
            .coerceIn(0L, targetDurationMillis)
        elapsedSeconds = (baseAccumulatedMillis / 1000L).toInt()
        progressFraction = (baseAccumulatedMillis.toFloat() / targetDurationMillis.toFloat().coerceAtLeast(1f))
            .safeClamp(0f, 1f)
        isRunning = false
        tickerJob?.cancel()
        tickerJob = null
        cancelScheduledSystemAlarms()
        invalidateSystemOverlayView()
    }

    fun resumeTimer() {
        if (isCompleted) {
            baseAccumulatedMillis = 0L
            elapsedSeconds = 0
            progressFraction = 0f
            firstAlertTriggered = false
            secondAlertTriggered = false
            isCompleted = false
            activeSessionId = SystemClock.elapsedRealtime()
            notifiedSessionAlerts.clear()
        }
        if (activeSessionId == 0L) {
            activeSessionId = SystemClock.elapsedRealtime()
        }
        lastStartRealtimeMillis = SystemClock.elapsedRealtime()
        isRunning = true
        isPillVisible = true
        syncSystemOverlayService()
        scheduleSystemAlarmsForRemainingTime(
            currentElapsedMs = baseAccumulatedMillis,
            targetTotalMs = targetDurationMillis
        )
        startTickerLoop()
        invalidateSystemOverlayView()
    }

    fun resetTimer() {
        tickerJob?.cancel()
        tickerJob = null
        stopActiveSoundAndVibration()
        cancelScheduledSystemAlarms()
        cancelSystemTimerNotifications()
        isRunning = false
        isCompleted = false
        baseAccumulatedMillis = 0L
        elapsedSeconds = 0
        progressFraction = 0f
        firstAlertTriggered = false
        secondAlertTriggered = false
        activeAlertBanner = null
        invalidateSystemOverlayView()
    }

    fun resetTimerAndStart() {
        resetTimer()
        activeSessionId = SystemClock.elapsedRealtime()
        notifiedSessionAlerts.clear()
        resumeTimer()
    }

    fun closeAndStopPill() {
        resetTimer()
        activeSessionId = 0L
        isPillVisible = false
        syncSystemOverlayService()
    }

    private fun startTickerLoop() {
        tickerJob?.cancel()
        val sessionSnapshot = activeSessionId
        tickerJob = timerScope.launch {
            while (isActive && isRunning) {
                val now = SystemClock.elapsedRealtime()
                val currentElapsedMs = (baseAccumulatedMillis + (now - lastStartRealtimeMillis))
                    .coerceAtLeast(0L)
                val targetTotalMs = targetDurationMillis
                val newSec = (currentElapsedMs.coerceAtMost(targetTotalMs) / 1000L).toInt()
                val newProgress = (currentElapsedMs.toFloat() / targetTotalMs.toFloat().coerceAtLeast(1f))
                    .safeClamp(0f, 1f)

                withContext(Dispatchers.Main) {
                    if (!isRunning) return@withContext

                    if (elapsedSeconds != newSec) {
                        elapsedSeconds = newSec
                    }
                    progressFraction = newProgress

                    // 1st Alert at 05:00 elapsed (when target > 5 minutes)
                    if (!firstAlertTriggered && targetMinutes > 5 && currentElapsedMs >= FIVE_MINUTES_MILLIS) {
                        firstAlertTriggered = true
                        activeAlertBanner = "5:00"
                        systemOverlayViewRef?.requestLayout()
                        dispatchAlertOutput(
                            alertType = ALERT_TYPE_FIVE_MIN,
                            targetMin = targetMinutes,
                            sessionId = sessionSnapshot
                        )
                        timerScope.launch {
                            delay(8000L)
                            withContext(Dispatchers.Main) {
                                if (activeAlertBanner == "5:00") {
                                    activeAlertBanner = null
                                    systemOverlayViewRef?.requestLayout()
                                    invalidateSystemOverlayView()
                                }
                            }
                        }
                    }

                    // 2nd Alert at total target duration completion
                    if (currentElapsedMs >= targetTotalMs) {
                        baseAccumulatedMillis = targetTotalMs
                        elapsedSeconds = (targetTotalMs / 1000L).toInt()
                        progressFraction = 1f
                        isRunning = false
                        isCompleted = true
                        if (!secondAlertTriggered) {
                            secondAlertTriggered = true
                            activeAlertBanner = "¡Listo! ${formatStopwatchSeconds(elapsedSeconds)}"
                            systemOverlayViewRef?.requestLayout()
                            dispatchAlertOutput(
                                alertType = ALERT_TYPE_COMPLETED,
                                targetMin = targetMinutes,
                                sessionId = sessionSnapshot
                            )
                        }
                    }

                    invalidateSystemOverlayView()
                }

                if (currentElapsedMs >= targetTotalMs) {
                    break
                }

                delay(250L)
            }
        }
    }

    /**
     * Invoked by PaymentPlanReminderReceiver when an OS AlarmManager broadcast fires while the
     * user is outside the app or the device is idle.
     */
    fun handleSystemAlarmBroadcast(
        context: Context,
        alertType: String,
        targetMinutes: Int,
        sessionId: Long
    ) {
        attachContext(context)
        val effectiveSession = if (sessionId > 0L) sessionId else activeSessionId
        dispatchAlertOutput(
            alertType = alertType,
            targetMin = targetMinutes.coerceIn(1, 15),
            sessionId = effectiveSession
        )

        // Also synchronize in-memory UI state if process is alive
        timerScope.launch(Dispatchers.Main) {
            if (alertType == ALERT_TYPE_FIVE_MIN && isRunning && !firstAlertTriggered) {
                firstAlertTriggered = true
                activeAlertBanner = "5:00"
                systemOverlayViewRef?.requestLayout()
                invalidateSystemOverlayView()
            } else if (alertType == ALERT_TYPE_COMPLETED && !isCompleted) {
                val totalMs = targetMinutes.coerceIn(1, 15) * 60_000L
                baseAccumulatedMillis = totalMs
                elapsedSeconds = (totalMs / 1000L).toInt()
                progressFraction = 1f
                isRunning = false
                isCompleted = true
                secondAlertTriggered = true
                activeAlertBanner = "¡Listo! ${formatStopwatchSeconds(elapsedSeconds)}"
                systemOverlayViewRef?.requestLayout()
                invalidateSystemOverlayView()
            }
        }
    }

    private fun dispatchAlertOutput(
        alertType: String,
        targetMin: Int,
        sessionId: Long
    ) {
        val dedupeKey = "${sessionId}_$alertType"
        if (!notifiedSessionAlerts.add(dedupeKey)) {
            return
        }

        val ctx = appContext
        val appOpenAndUnlocked = isAppOpenAndUnlocked(ctx)

        if (!appOpenAndUnlocked) {
            // User is outside the app or the phone is locked:
            // Launch ONLY the external system notification (1 single notification sound, no in-app audio overlap)
            if (ctx != null) {
                postSystemTimerNotification(
                    context = ctx,
                    alertType = alertType,
                    targetMin = targetMin
                )
            }
        } else {
            // User has the app open and unlocked:
            // Cancel the pending external AlarmManager broadcast for this alert so it doesn't fire redundantly,
            // and play ONLY 1 clean in-app alert sound without external notification overlap or audio saturation.
            cancelSpecificSystemAlarm(
                if (alertType == ALERT_TYPE_FIVE_MIN) ALARM_REQ_CODE_FIVE_MIN else ALARM_REQ_CODE_COMPLETED
            )
            if (!isMuted) {
                if (alertType == ALERT_TYPE_FIVE_MIN) {
                    playFiveMinuteAlertSound()
                } else {
                    triggerCompletionAlarmSequence()
                }
            }
        }
    }

    private fun scheduleSystemAlarmsForRemainingTime(
        currentElapsedMs: Long,
        targetTotalMs: Long
    ) {
        val ctx = appContext ?: return
        val alarmManager = ctx.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        val nowElapsedRealtime = SystemClock.elapsedRealtime()
        val sessionId = activeSessionId

        // 1. Schedule 5-Minute Alert if target > 5 min and not yet reached
        if (targetMinutes > 5 && currentElapsedMs < FIVE_MINUTES_MILLIS) {
            val remainingToFiveMin = (FIVE_MINUTES_MILLIS - currentElapsedMs).coerceAtLeast(500L)
            val triggerAtElapsed = nowElapsedRealtime + remainingToFiveMin
            val fiveMinIntent = Intent(ctx, PaymentPlanReminderReceiver::class.java).apply {
                action = ACTION_PRODUCTION_TIMER_ALERT
                putExtra(EXTRA_TIMER_ALERT_TYPE, ALERT_TYPE_FIVE_MIN)
                putExtra(EXTRA_TIMER_TARGET_MINUTES, targetMinutes)
                putExtra(EXTRA_TIMER_SESSION_ID, sessionId)
            }
            val pendingFiveMin = PendingIntent.getBroadcast(
                ctx,
                ALARM_REQ_CODE_FIVE_MIN,
                fiveMinIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            scheduleExactOrAllowWhileIdle(alarmManager, triggerAtElapsed, pendingFiveMin)
        }

        // 2. Schedule Final Completion Alert
        val remainingToCompletion = (targetTotalMs - currentElapsedMs).coerceAtLeast(500L)
        val triggerAtCompletion = nowElapsedRealtime + remainingToCompletion
        val completionIntent = Intent(ctx, PaymentPlanReminderReceiver::class.java).apply {
            action = ACTION_PRODUCTION_TIMER_ALERT
            putExtra(EXTRA_TIMER_ALERT_TYPE, ALERT_TYPE_COMPLETED)
            putExtra(EXTRA_TIMER_TARGET_MINUTES, targetMinutes)
            putExtra(EXTRA_TIMER_SESSION_ID, sessionId)
        }
        val pendingCompletion = PendingIntent.getBroadcast(
            ctx,
            ALARM_REQ_CODE_COMPLETED,
            completionIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        scheduleExactOrAllowWhileIdle(alarmManager, triggerAtCompletion, pendingCompletion)
    }

    private fun scheduleExactOrAllowWhileIdle(
        alarmManager: AlarmManager,
        triggerAtElapsedRealtime: Long,
        pendingIntent: PendingIntent
    ) {
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                alarmManager.setExactAndAllowWhileIdle(
                    AlarmManager.ELAPSED_REALTIME_WAKEUP,
                    triggerAtElapsedRealtime,
                    pendingIntent
                )
            } else {
                alarmManager.setExact(
                    AlarmManager.ELAPSED_REALTIME_WAKEUP,
                    triggerAtElapsedRealtime,
                    pendingIntent
                )
            }
        } catch (_: SecurityException) {
            try {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                    alarmManager.setAndAllowWhileIdle(
                        AlarmManager.ELAPSED_REALTIME_WAKEUP,
                        triggerAtElapsedRealtime,
                        pendingIntent
                    )
                } else {
                    alarmManager.set(
                        AlarmManager.ELAPSED_REALTIME_WAKEUP,
                        triggerAtElapsedRealtime,
                        pendingIntent
                    )
                }
            } catch (_: Throwable) {
            }
        } catch (_: Throwable) {
        }
    }

    private fun cancelSpecificSystemAlarm(reqCode: Int) {
        val ctx = appContext ?: return
        val alarmManager = ctx.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        try {
            val intent = Intent(ctx, PaymentPlanReminderReceiver::class.java).apply {
                action = ACTION_PRODUCTION_TIMER_ALERT
            }
            val pending = PendingIntent.getBroadcast(
                ctx,
                reqCode,
                intent,
                PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE
            )
            if (pending != null) {
                alarmManager.cancel(pending)
                pending.cancel()
            }
        } catch (_: Throwable) {
        }
    }

    private fun cancelScheduledSystemAlarms() {
        cancelSpecificSystemAlarm(ALARM_REQ_CODE_FIVE_MIN)
        cancelSpecificSystemAlarm(ALARM_REQ_CODE_COMPLETED)
    }

    private fun ensureTimerNotificationChannel(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val notificationManager =
                context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
            val soundUri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM)
                ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)
            val audioAttrs = AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_ALARM)
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                .build()
            val channel = NotificationChannel(
                TIMER_CHANNEL_ID,
                "Alertas del Cronómetro de Producción",
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = "Notificaciones de alerta a los 5 minutos y al finalizar el tiempo de horneada."
                enableVibration(true)
                vibrationPattern = longArrayOf(0, 400, 200, 400, 200, 600)
                lockscreenVisibility = Notification.VISIBILITY_PUBLIC
                setBypassDnd(true)
                if (soundUri != null) {
                    setSound(soundUri, audioAttrs)
                }
            }
            notificationManager.createNotificationChannel(channel)
        }
    }

    internal fun ensureOverlayForegroundChannel(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val notificationManager =
                context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
            val channel = NotificationChannel(
                OVERLAY_FGS_CHANNEL_ID,
                "Cronómetro Flotante de Producción",
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = "Mantiene el cronómetro flotante activo sobre cualquier aplicación."
                enableVibration(false)
                setSound(null, null)
                setShowBadge(false)
            }
            notificationManager.createNotificationChannel(channel)
        }
    }

    private fun postSystemTimerNotification(
        context: Context,
        alertType: String,
        targetMin: Int
    ) {
        ensureTimerNotificationChannel(context)

        val openAppIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra("OPEN_TAB", "PRODUCTION")
        }
        val requestCode = if (alertType == ALERT_TYPE_FIVE_MIN) NOTIFICATION_ID_FIVE_MIN else NOTIFICATION_ID_COMPLETED
        val contentPendingIntent = PendingIntent.getActivity(
            context,
            requestCode,
            openAppIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val targetFormatted = String.format(Locale.US, "%02d:00", targetMin)
        val title = if (alertType == ALERT_TYPE_FIVE_MIN) {
            "🔥 Cronómetro: ¡5:00 min transcurridos!"
        } else {
            "🔔 ¡Tiempo de Producción Completado ($targetFormatted)!"
        }
        val body = if (alertType == ALERT_TYPE_FIVE_MIN) {
            "Han pasado los primeros 5 minutos de horneada (Meta: $targetFormatted min). Revisa tu producción."
        } else {
            "El cronómetro alcanzó los $targetFormatted minutos configurados. ¡Tu tanda de producción está lista!"
        }

        val notification = NotificationCompat.Builder(context, TIMER_CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_lock_idle_alarm)
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setPriority(NotificationCompat.PRIORITY_MAX)
            .setCategory(NotificationCompat.CATEGORY_ALARM)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setOnlyAlertOnce(true)
            .setDefaults(NotificationCompat.DEFAULT_ALL)
            .setVibrate(longArrayOf(0, 350, 180, 450))
            .setAutoCancel(true)
            .setContentIntent(contentPendingIntent)
            .build()

        try {
            NotificationManagerCompat.from(context).notify(requestCode, notification)
        } catch (_: SecurityException) {
            // Ignore if POST_NOTIFICATIONS was denied by user
        } catch (_: Throwable) {
        }
    }

    private fun cancelSystemTimerNotifications() {
        val ctx = appContext ?: return
        try {
            val nm = NotificationManagerCompat.from(ctx)
            nm.cancel(NOTIFICATION_ID_FIVE_MIN)
            nm.cancel(NOTIFICATION_ID_COMPLETED)
        } catch (_: Throwable) {
        }
    }

    private fun stopActiveSoundAndVibration() {
        completionAlarmJob?.cancel()
        completionAlarmJob = null
        try {
            activeRingtone?.stop()
            activeRingtone = null
        } catch (_: Throwable) {
        }
        try {
            val ctx = appContext
            if (ctx != null) {
                val vibrator = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    (ctx.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager)?.defaultVibrator
                } else {
                    @Suppress("DEPRECATION")
                    ctx.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
                }
                vibrator?.cancel()
            }
        } catch (_: Throwable) {
        }
    }

    private fun triggerDeviceVibration(pattern: LongArray) {
        val ctx = appContext ?: return
        try {
            val vibrator = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                (ctx.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager)?.defaultVibrator
            } else {
                @Suppress("DEPRECATION")
                ctx.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
            }
            if (vibrator != null && vibrator.hasVibrator()) {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    vibrator.vibrate(VibrationEffect.createWaveform(pattern, -1))
                } else {
                    @Suppress("DEPRECATION")
                    vibrator.vibrate(pattern, -1)
                }
            }
        } catch (_: Throwable) {
        }
    }

    private fun playFiveMinuteAlertSound() {
        stopActiveSoundAndVibration()
        triggerDeviceVibration(longArrayOf(0, 280, 140, 320))
        completionAlarmJob = audioScope.launch {
            synthesizeSingleCleanChime(
                notesHz = listOf(
                    Triple(587.33, 160, 0.72), // D5
                    Triple(739.99, 160, 0.75), // F#5
                    Triple(880.00, 190, 0.78), // A5
                    Triple(1174.66, 360, 0.82) // D6
                ),
                gapMs = 45
            )
        }
    }

    private fun triggerCompletionAlarmSequence() {
        stopActiveSoundAndVibration()
        triggerDeviceVibration(longArrayOf(0, 360, 160, 420))
        completionAlarmJob = audioScope.launch {
            synthesizeSingleCleanChime(
                notesHz = listOf(
                    Triple(523.25, 160, 0.74), // C5
                    Triple(659.25, 160, 0.76), // E5
                    Triple(783.99, 180, 0.80), // G5
                    Triple(1046.50, 440, 0.84) // C6
                ),
                gapMs = 45
            )
        }
    }

    /**
     * Plays a single, clean, non-overlapping harmonic chime on a single AudioTrack stream
     * without duplicating streams or saturating the speaker.
     */
    private suspend fun synthesizeSingleCleanChime(
        notesHz: List<Triple<Double, Int, Double>>,
        gapMs: Int
    ) {
        var audioTrack: AudioTrack? = null
        try {
            val sampleRate = 22050
            val totalDurationMs = notesHz.sumOf { it.second + gapMs } + 80
            val totalSamples = ((sampleRate * totalDurationMs) / 1000.0).toInt().coerceAtLeast(1024)
            val buffer = ShortArray(totalSamples)

            var writeCursor = 0
            for ((freq, durationMs, volume) in notesHz) {
                val noteSamples = ((sampleRate * durationMs) / 1000.0).toInt()
                val gapSamples = ((sampleRate * gapMs) / 1000.0).toInt()
                val attackSamples = (sampleRate * 0.015).toInt().coerceAtLeast(1)

                for (i in 0 until noteSamples) {
                    val idx = writeCursor + i
                    if (idx >= totalSamples) break
                    val t = i.toDouble() / sampleRate.toDouble()
                    val attackEnv = if (i < attackSamples) i.toDouble() / attackSamples else 1.0
                    val decayEnv = exp(-2.8 * (i.toDouble() / noteSamples.toDouble()))
                    val env = attackEnv * decayEnv

                    val wave = (0.76 * sin(2.0 * PI * freq * t)) +
                        (0.18 * sin(2.0 * PI * (freq * 2.0) * t)) +
                        (0.06 * sin(2.0 * PI * (freq * 3.0) * t))

                    val sampleVal = (wave * env * volume * Short.MAX_VALUE).roundToInt()
                        .coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt())
                    buffer[idx] = sampleVal.toShort()
                }
                writeCursor += (noteSamples + gapSamples)
            }

            val minBuf = AudioTrack.getMinBufferSize(
                sampleRate,
                AudioFormat.CHANNEL_OUT_MONO,
                AudioFormat.ENCODING_PCM_16BIT
            )
            if (minBuf <= 0) return

            val format = AudioFormat.Builder()
                .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                .setSampleRate(sampleRate)
                .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                .build()

            val streamBufBytes = maxOf(minBuf * 2, 4096)

            audioTrack = AudioTrack.Builder()
                .setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_NOTIFICATION_EVENT)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                        .build()
                )
                .setAudioFormat(format)
                .setBufferSizeInBytes(streamBufBytes)
                .setTransferMode(AudioTrack.MODE_STREAM)
                .build()

            if (audioTrack.state != AudioTrack.STATE_INITIALIZED) {
                audioTrack.release()
                audioTrack = AudioTrack.Builder()
                    .setAudioAttributes(
                        AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_MEDIA)
                            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                            .build()
                    )
                    .setAudioFormat(format)
                    .setBufferSizeInBytes(streamBufBytes)
                    .setTransferMode(AudioTrack.MODE_STREAM)
                    .build()
            }

            if (audioTrack.state == AudioTrack.STATE_INITIALIZED) {
                audioTrack.play()
                audioTrack.write(buffer, 0, buffer.size)
                delay(totalDurationMs.toLong().coerceAtMost(2000L))
            }
        } catch (_: Throwable) {
            // Ignore audio hardware exceptions on headless/emulator environments
        } finally {
            try {
                audioTrack?.stop()
            } catch (_: Throwable) {
            }
            try {
                audioTrack?.release()
            } catch (_: Throwable) {
            }
        }
    }

    fun formatStopwatchSeconds(totalSeconds: Int): String {
        val safeSec = totalSeconds.coerceAtLeast(0)
        val minutes = safeSec / 60
        val seconds = safeSec % 60
        return String.format(Locale.US, "%02d:%02d", minutes, seconds)
    }
}

/**
 * Foreground Service + WindowManager controller that keeps the floating stopwatch pill
 * visible and freely draggable across the entire phone (Home screen and on top of any app).
 */
class ProductionFloatingTimerService : Service() {

    override fun onCreate() {
        super.onCreate()
        ProductionFireTimerManager.attachContext(this)
        startForegroundSafely()
        if (ProductionFireTimerManager.isTimerActive && ProductionFireTimerManager.canDrawSystemOverlay(this)) {
            attachGlobalWindowOverlayIfPermitted(this)
        } else {
            detachGlobalWindowOverlay()
            stopSelf()
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        ProductionFireTimerManager.attachContext(this)
        startForegroundSafely()
        if (ProductionFireTimerManager.isTimerActive && ProductionFireTimerManager.canDrawSystemOverlay(this)) {
            attachGlobalWindowOverlayIfPermitted(this)
        } else {
            detachGlobalWindowOverlay()
            stopSelf()
            return START_NOT_STICKY
        }
        return START_NOT_STICKY
    }

    override fun onDestroy() {
        detachGlobalWindowOverlay()
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    private fun startForegroundSafely() {
        try {
            ProductionFireTimerManager.ensureOverlayForegroundChannel(this)
            val openAppIntent = Intent(this, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
                putExtra("OPEN_TAB", "PRODUCTION")
            }
            val pendingIntent = PendingIntent.getActivity(
                this,
                ProductionFireTimerManager.NOTIFICATION_ID_OVERLAY_FGS,
                openAppIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            val notification = NotificationCompat.Builder(this, ProductionFireTimerManager.OVERLAY_FGS_CHANNEL_ID)
                .setSmallIcon(android.R.drawable.ic_lock_idle_alarm)
                .setContentTitle("Cronómetro Flotante Activo")
                .setContentText("El cronómetro de producción está visible sobre otras aplicaciones.")
                .setPriority(NotificationCompat.PRIORITY_LOW)
                .setOngoing(true)
                .setSilent(true)
                .setContentIntent(pendingIntent)
                .build()

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                startForeground(
                    ProductionFireTimerManager.NOTIFICATION_ID_OVERLAY_FGS,
                    notification,
                    ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE
                )
            } else {
                startForeground(ProductionFireTimerManager.NOTIFICATION_ID_OVERLAY_FGS, notification)
            }
        } catch (_: Throwable) {
        }
    }

    companion object {
        const val ACTION_SHOW_OR_UPDATE_OVERLAY = "com.example.ACTION_SHOW_OR_UPDATE_TIMER_OVERLAY"

        private val mainThreadHandler = Handler(Looper.getMainLooper())
        private val allAddedOverlayViews = java.util.concurrent.CopyOnWriteArrayList<ProductionSystemOverlayPillView>()

        @Volatile
        private var activeWindowManager: WindowManager? = null

        @Volatile
        private var activeOverlayView: ProductionSystemOverlayPillView? = null

        @Volatile
        private var activeLayoutParams: WindowManager.LayoutParams? = null

        @Synchronized
        fun attachGlobalWindowOverlayIfPermitted(context: Context) {
            val appCtx = context.applicationContext
            if (Looper.myLooper() != Looper.getMainLooper()) {
                mainThreadHandler.post { attachGlobalWindowOverlayIfPermitted(appCtx) }
                return
            }

            if (!ProductionFireTimerManager.isTimerActive || !ProductionFireTimerManager.canDrawSystemOverlay(appCtx)) {
                detachGlobalWindowOverlay()
                return
            }

            val existing = activeOverlayView
            if (existing != null) {
                ProductionFireTimerManager.registerSystemOverlayView(existing)
                existing.invalidate()
                return
            }

            try {
                val wm = appCtx.getSystemService(Context.WINDOW_SERVICE) as? WindowManager ?: return
                // Clean up any stale views before adding a single instance
                for (staleView in allAddedOverlayViews) {
                    try {
                        wm.removeViewImmediate(staleView)
                    } catch (_: Throwable) {
                        try {
                            wm.removeView(staleView)
                        } catch (_: Throwable) {
                        }
                    }
                }
                allAddedOverlayViews.clear()

                val dm = appCtx.resources.displayMetrics
                val density = dm.density
                val swConfig = AppOperationalPreferences.getStopwatchConfig(appCtx)
                val pillWidthPx = (336f * swConfig.scaleFactor * density).roundToInt()
                    .coerceIn((240f * density).roundToInt(), (dm.widthPixels - (16f * density).roundToInt()).coerceAtLeast(260))

                val defaultX = ((dm.widthPixels - pillWidthPx) / 2).coerceAtLeast(0)
                val defaultY = (44f * density).roundToInt()

                if (ProductionFireTimerManager.systemWindowX == Int.MIN_VALUE) {
                    ProductionFireTimerManager.systemWindowX = defaultX
                }
                if (ProductionFireTimerManager.systemWindowY == Int.MIN_VALUE) {
                    ProductionFireTimerManager.systemWindowY = defaultY
                }

                @Suppress("DEPRECATION")
                val windowType = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
                } else {
                    WindowManager.LayoutParams.TYPE_PHONE
                }

                val params = WindowManager.LayoutParams(
                    pillWidthPx,
                    WindowManager.LayoutParams.WRAP_CONTENT,
                    windowType,
                    WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                        WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                        WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL,
                    PixelFormat.TRANSLUCENT
                ).apply {
                    gravity = Gravity.TOP or Gravity.START
                    x = ProductionFireTimerManager.systemWindowX
                    y = ProductionFireTimerManager.systemWindowY
                }

                val overlayView = ProductionSystemOverlayPillView(
                    context = appCtx,
                    windowManager = wm,
                    windowLayoutParams = params
                )
                wm.addView(overlayView, params)
                allAddedOverlayViews.add(overlayView)
                activeWindowManager = wm
                activeOverlayView = overlayView
                activeLayoutParams = params
                ProductionFireTimerManager.registerSystemOverlayView(overlayView)
            } catch (_: Throwable) {
                ProductionFireTimerManager.registerSystemOverlayView(null)
            }
        }

        @Synchronized
        fun detachGlobalWindowOverlay() {
            if (Looper.myLooper() != Looper.getMainLooper()) {
                mainThreadHandler.post { detachGlobalWindowOverlay() }
                return
            }
            val view = activeOverlayView
            val wm = activeWindowManager
            activeOverlayView = null
            activeLayoutParams = null
            ProductionFireTimerManager.registerSystemOverlayView(null)
            if (wm != null) {
                if (view != null) {
                    try {
                        wm.removeViewImmediate(view)
                    } catch (_: Throwable) {
                        try {
                            wm.removeView(view)
                        } catch (_: Throwable) {
                        }
                    }
                }
                for (tracked in allAddedOverlayViews) {
                    if (tracked !== view) {
                        try {
                            wm.removeViewImmediate(tracked)
                        } catch (_: Throwable) {
                            try {
                                wm.removeView(tracked)
                            } catch (_: Throwable) {
                            }
                        }
                    }
                }
            }
            allAddedOverlayViews.clear()
        }
    }
}

/**
 * Custom hardware-accelerated Android View rendered inside [WindowManager] (`TYPE_APPLICATION_OVERLAY`)
 * so the stopwatch pill floats over the phone's Home screen and any other app, and can be dragged freely.
 */
internal class ProductionSystemOverlayPillView(
    context: Context,
    private val windowManager: WindowManager,
    private val windowLayoutParams: WindowManager.LayoutParams
) : View(context) {

    private val density = resources.displayMetrics.density
    private val scaledDensity = resources.displayMetrics.scaledDensity
    private val touchSlop = ViewConfiguration.get(context).scaledTouchSlop.toFloat().coerceAtLeast(8f * density)

    private var currentConfig = AppOperationalPreferences.getStopwatchConfig(context)
    private var pillHeightPx = 48f * currentConfig.scaleFactor * density
    private val bannerGapPx = 6f * density
    private val bannerHeightPx = 28f * density

    private val pillRect = RectF()
    private val clipPath = AndroidPath()
    private val wavePath = AndroidPath()
    private val crestPath = AndroidPath()
    private val bannerRect = RectF()

    private val trackPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
    }
    private val innerTrackPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
    }
    private val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 1.6f * density
    }
    private val firePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
    }
    private val wavePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
    }
    private val crestPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
    }
    private val sparkPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
    }
    private val markerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 2f * density
        strokeCap = Paint.Cap.ROUND
    }
    private val circleBtnPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
        color = AndroidColor.parseColor("#8C000000")
    }
    private val circleBtnBorderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 1f * density
    }
    private val iconPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 2f * density
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
        color = AndroidColor.WHITE
    }
    private val iconFillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
        color = AndroidColor.WHITE
    }
    private val mainTimePaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val targetTimePaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val subtitlePaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val bannerBgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
    }
    private val bannerBorderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 1.5f * density
        color = AndroidColor.parseColor("#FDE047")
    }
    private val bannerTextPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        textSize = 12f * scaledDensity
        color = AndroidColor.WHITE
        textAlign = Paint.Align.CENTER
    }

    // Button hit regions
    private val playPauseBounds = RectF()
    private val resetBounds = RectF()
    private val muteBounds = RectF()
    private val closeBounds = RectF()
    private val readoutBounds = RectF()

    private var downRawX = 0f
    private var downRawY = 0f
    private var initialWindowX = 0
    private var initialWindowY = 0
    private var isDragging = false

    private fun applyColorAlpha(baseColor: Int, alphaFraction: Float): Int {
        val alphaInt = (alphaFraction.coerceIn(0f, 1f) * 255f).roundToInt().coerceIn(0, 255)
        return AndroidColor.argb(
            alphaInt,
            AndroidColor.red(baseColor),
            AndroidColor.green(baseColor),
            AndroidColor.blue(baseColor)
        )
    }

    fun refreshAppearanceMetrics() {
        currentConfig = AppOperationalPreferences.getStopwatchConfig(context)
        val scale = currentConfig.scaleFactor
        pillHeightPx = 48f * scale * density
        val dm = resources.displayMetrics
        val targetW = (336f * scale * density).roundToInt()
            .coerceIn((240f * density).roundToInt(), (dm.widthPixels - (16f * density).roundToInt()).coerceAtLeast(240))
        if (windowLayoutParams.width != targetW) {
            windowLayoutParams.width = targetW
            windowLayoutParams.x = windowLayoutParams.x.coerceIn(0, (dm.widthPixels - targetW).coerceAtLeast(0))
            try {
                windowManager.updateViewLayout(this, windowLayoutParams)
            } catch (_: Throwable) {
            }
        }
    }

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        currentConfig = AppOperationalPreferences.getStopwatchConfig(context)
        pillHeightPx = 48f * currentConfig.scaleFactor * density
        val desiredW = MeasureSpec.getSize(widthMeasureSpec).coerceAtLeast((240f * density).roundToInt())
        val hasBanner = ProductionFireTimerManager.activeAlertBanner != null
        val desiredH = if (hasBanner) {
            (pillHeightPx + bannerGapPx + bannerHeightPx + 4f * density).roundToInt()
        } else {
            (pillHeightPx + 2f * density).roundToInt()
        }
        setMeasuredDimension(desiredW, desiredH)
    }

    override fun onDraw(canvas: AndroidCanvas) {
        super.onDraw(canvas)
        currentConfig = AppOperationalPreferences.getStopwatchConfig(context)
        val scale = currentConfig.scaleFactor
        val preset = currentConfig.colorPreset
        pillHeightPx = 48f * scale * density

        val w = width.toFloat()
        val h = pillHeightPx
        if (w <= 24f || h <= 8f) return

        val progress = ProductionFireTimerManager.progressFraction.safeClamp(0f, 1f)
        val fillWidth = (w * progress).safeClamp(0f, w)
        val targetMinutes = ProductionFireTimerManager.targetMinutes
        val isRunning = ProductionFireTimerManager.isRunning
        val isCompleted = ProductionFireTimerManager.isCompleted
        val isMuted = ProductionFireTimerManager.isMuted
        val firstAlertTriggered = ProductionFireTimerManager.firstAlertTriggered
        val alertBanner = ProductionFireTimerManager.activeAlertBanner
        val flamePhase = ((SystemClock.uptimeMillis() % 1000L).toFloat() / 1000f) * (2f * PI.toFloat())

        val trackBase = AndroidColor.parseColor(preset.trackHex)
        val innerTrackBase = AndroidColor.parseColor(preset.innerTrackHex)
        val primaryColor = AndroidColor.parseColor(preset.primaryHex)
        val secondaryColor = AndroidColor.parseColor(preset.secondaryHex)
        val sparkColor = AndroidColor.parseColor(preset.sparkHex)
        val deepColor = AndroidColor.parseColor(preset.deepHex)
        val borderColor = AndroidColor.parseColor(preset.borderHex)
        val textColor = AndroidColor.parseColor(preset.textHex)

        trackPaint.color = applyColorAlpha(trackBase, currentConfig.backgroundAlpha)
        innerTrackPaint.color = applyColorAlpha(innerTrackBase, currentConfig.backgroundAlpha)
        sparkPaint.color = applyColorAlpha(sparkColor, 0.85f)

        val inset = 1.2f * density
        pillRect.set(inset, inset, w - inset, h - inset)
        val radius = h / 2f

        // 1. Pill background & clipped progress/fire bar
        canvas.drawRoundRect(pillRect, radius, radius, trackPaint)

        canvas.save()
        clipPath.reset()
        clipPath.addRoundRect(pillRect, radius, radius, AndroidPath.Direction.CW)
        canvas.clipPath(clipPath)

        canvas.drawRoundRect(pillRect, radius, radius, innerTrackPaint)

        if (targetMinutes > 5) {
            val fiveMinX = (w * (5f / targetMinutes.toFloat().coerceAtLeast(1f))).safeClamp(12f, w - 12f)
            markerPaint.color = if (firstAlertTriggered) {
                applyColorAlpha(sparkColor, 0.88f)
            } else {
                applyColorAlpha(primaryColor, 0.45f)
            }
            canvas.drawLine(fiveMinX, 4f * density, fiveMinX, h - 4f * density, markerPaint)
        }

        if (fillWidth > 1.5f) {
            val safeEndX = maxOf(fillWidth, 24f)
            firePaint.shader = LinearGradient(
                0f, 0f, safeEndX, 0f,
                intArrayOf(deepColor, secondaryColor, primaryColor, sparkColor),
                null,
                Shader.TileMode.CLAMP
            )
            canvas.drawRect(0f, 0f, fillWidth, h, firePaint)

            if (currentConfig.showFireEffect) {
                wavePath.reset()
                wavePath.moveTo(0f, h)
                val steps = 18
                val stepX = fillWidth / steps.toFloat()
                for (i in 0..steps) {
                    val x = i * stepX
                    val normX = (x / w) * 10f
                    val wave = sin(normX + flamePhase) * (h * 0.14f) +
                        cos(normX * 1.6f - flamePhase) * (h * 0.08f)
                    val y = (h * 0.24f + wave).safeClamp(2f, h * 0.60f)
                    wavePath.lineTo(x, y)
                }
                wavePath.lineTo(fillWidth, h)
                wavePath.close()

                wavePaint.shader = LinearGradient(
                    0f, 0f, 0f, maxOf(h, 10f),
                    intArrayOf(
                        applyColorAlpha(sparkColor, 0.55f),
                        applyColorAlpha(primaryColor, 0.75f),
                        applyColorAlpha(deepColor, 0.85f)
                    ),
                    null,
                    Shader.TileMode.CLAMP
                )
                canvas.drawPath(wavePath, wavePaint)

                if (fillWidth > 12f && progress < 0.995f) {
                    crestPath.reset()
                    val baseX = (fillWidth - 8f * density).safeClamp(0f, w - 2f)
                    crestPath.moveTo(baseX, 0f)
                    val tongueCount = 4
                    for (tIdx in 0..tongueCount) {
                        val fracY = tIdx.toFloat() / tongueCount.toFloat()
                        val y = fracY * h
                        val flicker = sin(flamePhase * 2f + tIdx * 1.4f) * (5f * scale * density)
                        val tipX = (fillWidth + flicker.coerceAtLeast(-3f)).safeClamp(baseX + 1f, w)
                        crestPath.lineTo(tipX, y)
                    }
                    crestPath.lineTo(baseX, h)
                    crestPath.close()

                    crestPaint.shader = LinearGradient(
                        baseX, 0f, maxOf(baseX + 8f, fillWidth + 10f * density), 0f,
                        intArrayOf(secondaryColor, sparkColor, AndroidColor.parseColor("#E6FFFFFF")),
                        null,
                        Shader.TileMode.CLAMP
                    )
                    canvas.drawPath(crestPath, crestPaint)

                    for (s in 0 until 5) {
                        val phaseShift = ((flamePhase / (2f * PI.toFloat())) + s * 0.19f) % 1f
                        val sparkX = (fillWidth * (0.15f + 0.82f * phaseShift)).safeClamp(2f, fillWidth)
                        val sparkY = (h * (0.20f + 0.60f * ((sin(flamePhase + s * 2.1f) + 1f) * 0.5f))).safeClamp(2f, h - 2f)
                        canvas.drawCircle(sparkX, sparkY, (1.5f + (s % 2) * 0.8f) * scale * density, sparkPaint)
                    }
                }
            }
        }
        canvas.restore()

        // Optional border
        if (currentConfig.showBorder) {
            borderPaint.color = when {
                isCompleted -> AndroidColor.parseColor("#FACC15")
                alertBanner != null -> sparkColor
                isRunning -> borderColor
                else -> AndroidColor.parseColor("#64748B")
            }
            canvas.drawRoundRect(pillRect, radius, radius, borderPaint)
        }

        // 2. Left fire badge icon + Stopwatch Readout
        val centerY = h / 2f
        val leftBadgeR = 14.5f * scale * density
        val leftBadgeCx = (10f * density) + leftBadgeR
        canvas.drawCircle(leftBadgeCx, centerY, leftBadgeR, circleBtnPaint)
        circleBtnBorderPaint.color = if (isCompleted) AndroidColor.parseColor("#FDE047") else borderColor
        canvas.drawCircle(leftBadgeCx, centerY, leftBadgeR, circleBtnBorderPaint)

        // Flame icon inside left badge
        iconFillPaint.color = if (isCompleted) AndroidColor.parseColor("#FDE047") else primaryColor
        val flameHalfH = 6.8f * scale * density
        val flameTop = centerY - flameHalfH
        val flameBot = centerY + flameHalfH
        val flamePath = AndroidPath().apply {
            moveTo(leftBadgeCx, flameTop)
            cubicTo(
                leftBadgeCx + 6.2f * scale * density, centerY - 1.8f * scale * density,
                leftBadgeCx + 5.2f * scale * density, flameBot,
                leftBadgeCx, flameBot
            )
            cubicTo(
                leftBadgeCx - 5.2f * scale * density, flameBot,
                leftBadgeCx - 6.2f * scale * density, centerY - 1.8f * scale * density,
                leftBadgeCx, flameTop
            )
            close()
        }
        canvas.drawPath(flamePath, iconFillPaint)

        // Typography readout
        mainTimePaint.typeface = currentConfig.fontOption.resolveAndroidTypeface(context, currentConfig.isBold, false)
        mainTimePaint.textSize = (18f * scale) * scaledDensity
        mainTimePaint.color = textColor

        targetTimePaint.typeface = currentConfig.fontOption.resolveAndroidTypeface(context, false, false)
        targetTimePaint.textSize = (10.5f * scale) * scaledDensity
        targetTimePaint.color = applyColorAlpha(textColor, 0.78f)

        val textStartX = leftBadgeCx + leftBadgeR + 7f * scale * density
        val elapsedStr = ProductionFireTimerManager.formatStopwatchSeconds(ProductionFireTimerManager.elapsedSeconds)
        val targetStr = "/${String.format(Locale.US, "%02d:00", targetMinutes)}"

        val compactTag: String? = when {
            isCompleted -> "¡Listo!"
            firstAlertTriggered && targetMinutes > 5 -> "5m ✓"
            else -> null
        }

        val timeY = if (compactTag != null) {
            centerY - 1.5f * scale * density
        } else {
            centerY - ((mainTimePaint.descent() + mainTimePaint.ascent()) / 2f)
        }
        canvas.drawText(elapsedStr, textStartX, timeY, mainTimePaint)
        val elapsedWidth = mainTimePaint.measureText(elapsedStr)
        canvas.drawText(targetStr, textStartX + elapsedWidth + 3f * scale * density, timeY, targetTimePaint)

        if (compactTag != null) {
            subtitlePaint.typeface = currentConfig.fontOption.resolveAndroidTypeface(context, true, false)
            subtitlePaint.textSize = (9.5f * scale) * scaledDensity
            subtitlePaint.color = if (isCompleted) AndroidColor.parseColor("#FDE047") else sparkColor
            canvas.drawText(compactTag, textStartX, centerY + 12.5f * scale * density, subtitlePaint)
        }

        // 3. Right 4 compact control buttons: Play/Pause, Reset, Mute, Close
        val btnRadius = 13.8f * scale * density
        val btnGap = 4.2f * scale * density
        val rightPadding = 9f * density

        val closeCx = w - rightPadding - btnRadius
        val muteCx = closeCx - (btnRadius * 2f + btnGap)
        val resetCx = muteCx - (btnRadius * 2f + btnGap)
        val playCx = resetCx - (btnRadius * 2f + btnGap)

        readoutBounds.set(0f, 0f, playCx - btnRadius - 4f * density, h)
        playPauseBounds.set(playCx - btnRadius, centerY - btnRadius, playCx + btnRadius, centerY + btnRadius)
        resetBounds.set(resetCx - btnRadius, centerY - btnRadius, resetCx + btnRadius, centerY + btnRadius)
        muteBounds.set(muteCx - btnRadius, centerY - btnRadius, muteCx + btnRadius, centerY + btnRadius)
        closeBounds.set(closeCx - btnRadius, centerY - btnRadius, closeCx + btnRadius, centerY + btnRadius)

        // Play/Pause button
        canvas.drawCircle(playCx, centerY, btnRadius, circleBtnPaint)
        if (isRunning) {
            iconPaint.color = AndroidColor.WHITE
            val barHalfH = 5f * scale * density
            val barOffset = 2.8f * scale * density
            canvas.drawLine(playCx - barOffset, centerY - barHalfH, playCx - barOffset, centerY + barHalfH, iconPaint)
            canvas.drawLine(playCx + barOffset, centerY - barHalfH, playCx + barOffset, centerY + barHalfH, iconPaint)
        } else {
            iconFillPaint.color = AndroidColor.WHITE
            val playPath = AndroidPath().apply {
                moveTo(playCx - 3f * scale * density, centerY - 5.2f * scale * density)
                lineTo(playCx + 5.2f * scale * density, centerY)
                lineTo(playCx - 3f * scale * density, centerY + 5.2f * scale * density)
                close()
            }
            canvas.drawPath(playPath, iconFillPaint)
        }

        // Reset button
        canvas.drawCircle(resetCx, centerY, btnRadius, circleBtnPaint)
        iconPaint.color = AndroidColor.WHITE
        val arcR = 5.2f * scale * density
        val arcRect = RectF(resetCx - arcR, centerY - arcR, resetCx + arcR, centerY + arcR)
        canvas.drawArc(arcRect, -40f, 285f, false, iconPaint)
        canvas.drawLine(resetCx + arcR - 1f * density, centerY - 4f * scale * density, resetCx + arcR + 2.2f * density, centerY - 1f * density, iconPaint)

        // Mute button
        canvas.drawCircle(muteCx, centerY, btnRadius, circleBtnPaint)
        val muteColor = if (isMuted) AndroidColor.parseColor("#FCA5A5") else AndroidColor.WHITE
        iconFillPaint.color = muteColor
        iconPaint.color = muteColor
        val spkPath = AndroidPath().apply {
            moveTo(muteCx - 5.2f * scale * density, centerY - 2.2f * scale * density)
            lineTo(muteCx - 2.2f * scale * density, centerY - 2.2f * scale * density)
            lineTo(muteCx + 1.4f * scale * density, centerY - 5.2f * scale * density)
            lineTo(muteCx + 1.4f * scale * density, centerY + 5.2f * scale * density)
            lineTo(muteCx - 2.2f * scale * density, centerY + 2.2f * scale * density)
            lineTo(muteCx - 5.2f * scale * density, centerY + 2.2f * scale * density)
            close()
        }
        canvas.drawPath(spkPath, iconFillPaint)
        if (isMuted) {
            canvas.drawLine(muteCx + 2.8f * scale * density, centerY - 3f * scale * density, muteCx + 6.4f * scale * density, centerY + 3f * scale * density, iconPaint)
            canvas.drawLine(muteCx + 6.4f * scale * density, centerY - 3f * scale * density, muteCx + 2.8f * scale * density, centerY + 3f * scale * density, iconPaint)
        } else {
            val waveRect = RectF(muteCx - 1f * density, centerY - 4f * scale * density, muteCx + 5.2f * scale * density, centerY + 4f * scale * density)
            canvas.drawArc(waveRect, -45f, 90f, false, iconPaint)
        }

        // Close button
        canvas.drawCircle(closeCx, centerY, btnRadius, circleBtnPaint)
        iconPaint.color = AndroidColor.parseColor("#FCA5A5")
        val xHalf = 4.2f * scale * density
        canvas.drawLine(closeCx - xHalf, centerY - xHalf, closeCx + xHalf, centerY + xHalf, iconPaint)
        canvas.drawLine(closeCx + xHalf, centerY - xHalf, closeCx - xHalf, centerY + xHalf, iconPaint)

        // 4. Optional Alert Banner underneath the pill
        if (alertBanner != null) {
            val bannerTop = pillHeightPx + bannerGapPx
            val bannerBot = bannerTop + bannerHeightPx
            val bannerW = (w * 0.72f).coerceAtMost(w - 16f * density)
            val bannerLeft = (w - bannerW) / 2f
            bannerRect.set(bannerLeft, bannerTop, bannerLeft + bannerW, bannerBot)
            bannerBgPaint.color = if (isCompleted) deepColor else secondaryColor
            val bannerR = bannerHeightPx / 2f
            canvas.drawRoundRect(bannerRect, bannerR, bannerR, bannerBgPaint)
            canvas.drawRoundRect(bannerRect, bannerR, bannerR, bannerBorderPaint)
            val textY = bannerRect.centerY() - ((bannerTextPaint.descent() + bannerTextPaint.ascent()) / 2f)
            canvas.drawText("$alertBanner  •  OK", bannerRect.centerX(), textY, bannerTextPaint)
        }

        // Keep smooth animation ticking while running
        if (isRunning) {
            postInvalidateDelayed(42L)
        }
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                downRawX = event.rawX
                downRawY = event.rawY
                initialWindowX = windowLayoutParams.x
                initialWindowY = windowLayoutParams.y
                isDragging = false
                return true
            }
            MotionEvent.ACTION_MOVE -> {
                val dx = event.rawX - downRawX
                val dy = event.rawY - downRawY
                if (!isDragging && hypot(dx, dy) > touchSlop) {
                    isDragging = true
                }
                if (isDragging) {
                    val dm = resources.displayMetrics
                    val maxX = (dm.widthPixels - width).coerceAtLeast(0)
                    val maxY = (dm.heightPixels - height).coerceAtLeast(0)
                    val newX = (initialWindowX + dx.roundToInt()).coerceIn(0, maxX)
                    val newY = (initialWindowY + dy.roundToInt()).coerceIn(0, maxY)
                    windowLayoutParams.x = newX
                    windowLayoutParams.y = newY
                    ProductionFireTimerManager.systemWindowX = newX
                    ProductionFireTimerManager.systemWindowY = newY
                    try {
                        windowManager.updateViewLayout(this, windowLayoutParams)
                    } catch (_: Throwable) {
                    }
                }
                return true
            }
            MotionEvent.ACTION_UP -> {
                if (!isDragging) {
                    val tx = event.x
                    val ty = event.y
                    val hitPad = 4f * density
                    when {
                        closeBounds.contains(tx, ty) || (hypot(tx - closeBounds.centerX(), ty - closeBounds.centerY()) <= closeBounds.width() / 2f + hitPad) -> {
                            ProductionFireTimerManager.closeAndStopPill()
                        }
                        muteBounds.contains(tx, ty) || (hypot(tx - muteBounds.centerX(), ty - muteBounds.centerY()) <= muteBounds.width() / 2f + hitPad) -> {
                            ProductionFireTimerManager.toggleMute()
                        }
                        resetBounds.contains(tx, ty) || (hypot(tx - resetBounds.centerX(), ty - resetBounds.centerY()) <= resetBounds.width() / 2f + hitPad) -> {
                            ProductionFireTimerManager.resetTimerAndStart()
                        }
                        playPauseBounds.contains(tx, ty) || (hypot(tx - playPauseBounds.centerX(), ty - playPauseBounds.centerY()) <= playPauseBounds.width() / 2f + hitPad) -> {
                            ProductionFireTimerManager.togglePauseResume()
                        }
                        ProductionFireTimerManager.activeAlertBanner != null && bannerRect.contains(tx, ty) -> {
                            ProductionFireTimerManager.dismissAlertBanner()
                        }
                        readoutBounds.contains(tx, ty) -> {
                            ProductionFireTimerManager.openSelectorModalFromSystemOverlay()
                        }
                    }
                }
                isDragging = false
                return true
            }
            MotionEvent.ACTION_CANCEL -> {
                isDragging = false
                return true
            }
        }
        return super.onTouchEvent(event)
    }
}

/**
 * Global floating pill overlay with a procedural animated fire bar that fills proportionally
 * to the elapsed time (counting UP from 00:00 to target 01:00..15:00).
 *
 * When system overlay permission (`Settings.canDrawOverlays`) is granted, [ProductionFloatingTimerService]
 * renders the persistent system-wide [ProductionSystemOverlayPillView] over the entire phone (Home screen
 * and all apps), and this in-app Compose overlay hides automatically so there is never a duplicate pill.
 * When system overlay permission has not been granted yet, this Compose overlay renders inside the app
 * with full-screen drag freedom and a 1-tap button to enable `"Flotar en todo el teléfono"`.
 */
@Composable
fun ProductionFireTimerPillOverlay(
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val isTimerActive = ProductionFireTimerManager.isTimerActive

    LaunchedEffect(context, isTimerActive) {
        ProductionFireTimerManager.attachContext(context)
        ProductionFireTimerManager.syncSystemOverlayService()
    }

    DisposableEffect(lifecycleOwner, context) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                val granted = ProductionFireTimerManager.refreshOverlayPermissionState(context)
                if (granted && ProductionFireTimerManager.isTimerActive) {
                    ProductionFireTimerManager.syncSystemOverlayService()
                } else if (!ProductionFireTimerManager.isTimerActive) {
                    ProductionFloatingTimerService.detachGlobalWindowOverlay()
                }
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    // Only display the superimposed stopwatch when the timer is actively running/paused/completed in an active session
    if (!isTimerActive) return
    // If system-wide WindowManager overlay permission is granted or already attached, never render the in-app
    // Compose pill simultaneously — prevents duplicate stacked pills when dragging.
    if (ProductionFireTimerManager.isSystemOverlayAttached || ProductionFireTimerManager.canDrawSystemOverlay(context)) return

    val targetMinutes = ProductionFireTimerManager.targetMinutes
    val isRunning = ProductionFireTimerManager.isRunning
    val isCompleted = ProductionFireTimerManager.isCompleted
    val isMuted = ProductionFireTimerManager.isMuted
    val firstAlertTriggered = ProductionFireTimerManager.firstAlertTriggered
    val alertBanner = ProductionFireTimerManager.activeAlertBanner
    val hasOverlayPermission = ProductionFireTimerManager.hasSystemOverlayPermission

    val swConfig by AppOperationalPreferences.stopwatchConfigFlow.collectAsState()
    val scale = swConfig.scaleFactor
    val preset = swConfig.colorPreset

    val infiniteTransition = rememberInfiniteTransition(label = "fire_pill_anim")
    val flamePhase by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = (2f * PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "flame_phase"
    )

    val wavePath = remember { Path() }
    val crestPath = remember { Path() }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .zIndex(999f)
            .padding(top = 10.dp, start = 12.dp, end = 12.dp),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier
                .offset {
                    IntOffset(
                        ProductionFireTimerManager.pillOffsetX.roundToInt(),
                        ProductionFireTimerManager.pillOffsetY.roundToInt()
                    )
                }
                .pointerInput(Unit) {
                    detectDragGestures { change, dragAmount ->
                        change.consume()
                        ProductionFireTimerManager.pillOffsetX =
                            (ProductionFireTimerManager.pillOffsetX + dragAmount.x).safeClamp(-800f, 800f)
                        ProductionFireTimerManager.pillOffsetY =
                            (ProductionFireTimerManager.pillOffsetY + dragAmount.y).safeClamp(-60f, 2200f)
                    }
                }
        ) {
            val borderColor = when {
                isCompleted -> Color(0xFFFACC15)
                alertBanner != null -> preset.sparkColor
                isRunning -> preset.borderColor
                else -> Color(0xFF64748B)
            }

            Surface(
                shape = RoundedCornerShape(50),
                color = preset.trackColor.copy(alpha = swConfig.backgroundAlpha),
                border = if (swConfig.showBorder) {
                    BorderStroke(if (isCompleted || alertBanner != null) 2.dp else 1.5.dp, borderColor)
                } else {
                    null
                },
                shadowElevation = 12.dp,
                modifier = Modifier
                    .width((336f * scale).dp.coerceIn(250.dp, 400.dp))
                    .height((48f * scale).dp)
                    .clip(RoundedCornerShape(50))
                    .testTag("production_fire_timer_pill")
            ) {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.CenterStart
                ) {
                    // 1. Progress / Fire Bar Canvas
                    Canvas(
                        modifier = Modifier
                            .fillMaxSize()
                            .clip(RoundedCornerShape(50))
                    ) {
                        val w = size.width
                        val h = size.height
                        if (w <= 24f || h <= 8f) return@Canvas

                        val progress = ProductionFireTimerManager.progressFraction.safeClamp(0f, 1f)
                        val fillWidth = (w * progress).safeClamp(0f, w)

                        drawRoundRect(
                            color = preset.innerTrackColor.copy(alpha = swConfig.backgroundAlpha),
                            cornerRadius = CornerRadius(h / 2f, h / 2f)
                        )

                        if (targetMinutes > 5) {
                            val fiveMinX = (w * (5f / targetMinutes.toFloat().coerceAtLeast(1f)))
                                .safeClamp(12f, w - 12f)
                            val markerColor = if (firstAlertTriggered) {
                                preset.sparkColor.copy(alpha = 0.85f)
                            } else {
                                preset.primaryColor.copy(alpha = 0.45f)
                            }
                            drawLine(
                                color = markerColor,
                                start = Offset(fiveMinX, 4f),
                                end = Offset(fiveMinX, h - 4f),
                                strokeWidth = 2.dp.toPx(),
                                cap = StrokeCap.Round
                            )
                        }

                        if (fillWidth > 1.5f) {
                            val safeEndX = maxOf(fillWidth, 24f)
                            val fireCoreBrush = Brush.horizontalGradient(
                                colors = listOf(
                                    preset.deepColor,
                                    preset.secondaryColor,
                                    preset.primaryColor,
                                    preset.sparkColor
                                ),
                                startX = 0f,
                                endX = safeEndX
                            )

                            drawRect(
                                brush = fireCoreBrush,
                                topLeft = Offset.Zero,
                                size = Size(fillWidth, h)
                            )

                            if (swConfig.showFireEffect) {
                                wavePath.reset()
                                wavePath.moveTo(0f, h)
                                val steps = 20
                                val stepX = fillWidth / steps.toFloat()
                                for (i in 0..steps) {
                                    val x = i * stepX
                                    val normX = (x / w) * 10f
                                    val wave = sin(normX + flamePhase) * (h * 0.14f) +
                                        cos(normX * 1.6f - flamePhase) * (h * 0.08f)
                                    val y = (h * 0.24f + wave).safeClamp(2f, h * 0.60f)
                                    wavePath.lineTo(x, y)
                                }
                                wavePath.lineTo(fillWidth, h)
                                wavePath.close()

                                drawPath(
                                    path = wavePath,
                                    brush = Brush.verticalGradient(
                                        colors = listOf(
                                            preset.sparkColor.copy(alpha = 0.55f),
                                            preset.primaryColor.copy(alpha = 0.75f),
                                            preset.deepColor.copy(alpha = 0.85f)
                                        ),
                                        startY = 0f,
                                        endY = maxOf(h, 10f)
                                    )
                                )

                                if (fillWidth > 12f && progress < 0.995f) {
                                    crestPath.reset()
                                    val baseX = (fillWidth - 8.dp.toPx()).safeClamp(0f, w - 2f)
                                    crestPath.moveTo(baseX, 0f)
                                    val tongueCount = 4
                                    for (tIdx in 0..tongueCount) {
                                        val fracY = tIdx.toFloat() / tongueCount.toFloat()
                                        val y = fracY * h
                                        val flicker = sin(flamePhase * 2f + tIdx * 1.4f) * (6f * scale).dp.toPx()
                                        val tipX = (fillWidth + flicker.coerceAtLeast(-3f))
                                            .safeClamp(baseX + 1f, w)
                                        crestPath.lineTo(tipX, y)
                                    }
                                    crestPath.lineTo(baseX, h)
                                    crestPath.close()

                                    val crestStartX = baseX
                                    val crestEndX = maxOf(crestStartX + 8f, fillWidth + 10.dp.toPx())
                                    drawPath(
                                        path = crestPath,
                                        brush = Brush.horizontalGradient(
                                            colors = listOf(
                                                preset.secondaryColor,
                                                preset.sparkColor,
                                                Color.White.copy(alpha = 0.9f)
                                            ),
                                            startX = crestStartX,
                                            endX = crestEndX
                                        )
                                    )

                                    val sparkCount = 6
                                    for (s in 0 until sparkCount) {
                                        val phaseShift = ((flamePhase / (2f * PI.toFloat())) + s * 0.17f) % 1f
                                        val sparkX = (fillWidth * (0.15f + 0.82f * phaseShift))
                                            .safeClamp(2f, fillWidth)
                                        val sparkY = (h * (0.20f + 0.60f * ((sin(flamePhase + s * 2.1f) + 1f) * 0.5f)))
                                            .safeClamp(2f, h - 2f)
                                        drawCircle(
                                            color = preset.sparkColor.copy(alpha = 0.82f),
                                            radius = ((1.5f + (s % 2) * 0.9f) * scale).dp.toPx(),
                                            center = Offset(sparkX, sparkY)
                                        )
                                    }
                                }
                            }
                        }

                        drawRoundRect(
                            brush = Brush.verticalGradient(
                                colors = listOf(
                                    Color.White.copy(alpha = 0.16f),
                                    Color.Transparent
                                ),
                                startY = 0f,
                                endY = maxOf(h * 0.45f, 4f)
                            ),
                            cornerRadius = CornerRadius(h / 2f, h / 2f)
                        )
                    }

                    // 2. Foreground Content Row
                    Row(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(horizontal = (10f * scale).dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy((7f * scale).dp),
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(24.dp))
                                .clickable {
                                    ProductionFireTimerManager.dismissAlertBanner()
                                    ProductionFireTimerManager.openSelectorModal()
                                }
                                .padding(vertical = 2.dp)
                                .testTag("fire_timer_pill_readout")
                        ) {
                            Surface(
                                shape = CircleShape,
                                color = Color.Black.copy(alpha = 0.55f),
                                border = BorderStroke(
                                    1.dp,
                                    if (isCompleted) Color(0xFFFDE047) else preset.borderColor
                                ),
                                modifier = Modifier.size((30f * scale).dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = if (isCompleted) {
                                            Icons.Default.NotificationsActive
                                        } else {
                                            Icons.Default.LocalFireDepartment
                                        },
                                        contentDescription = "Cronómetro",
                                        tint = if (isCompleted) Color(0xFFFDE047) else preset.primaryColor,
                                        modifier = Modifier.size((18f * scale).dp)
                                    )
                                }
                            }

                            Column(verticalArrangement = Arrangement.Center) {
                                StopwatchAscendingReadoutText(
                                    targetMinutes = targetMinutes,
                                    scaleFactor = scale,
                                    fontFamily = swConfig.fontOption.composeFontFamily,
                                    isBold = swConfig.isBold,
                                    textColor = preset.textColor
                                )

                                val compactStatus: String? = when {
                                    isCompleted -> "¡Listo!"
                                    firstAlertTriggered && targetMinutes > 5 -> "5m ✓"
                                    else -> null
                                }
                                if (compactStatus != null) {
                                    Text(
                                        text = compactStatus,
                                        style = MaterialTheme.typography.labelSmall.copy(fontSize = (9.5f * scale).sp),
                                        fontFamily = swConfig.fontOption.composeFontFamily,
                                        fontWeight = FontWeight.Bold,
                                        color = if (isCompleted) Color(0xFFFDE047) else preset.sparkColor,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }

                        // Compact Action Controls
                        val btnSize = (28f * scale).dp
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy((4f * scale).dp)
                        ) {
                            Surface(
                                shape = CircleShape,
                                color = Color.Black.copy(alpha = 0.55f),
                                modifier = Modifier
                                    .size(btnSize)
                                    .clip(CircleShape)
                                    .clickable { ProductionFireTimerManager.togglePauseResume() }
                                    .testTag("fire_timer_pill_play_pause")
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = if (isRunning) Icons.Default.Pause else Icons.Default.PlayArrow,
                                        contentDescription = if (isRunning) "Pausar" else "Iniciar",
                                        tint = Color.White,
                                        modifier = Modifier.size((16f * scale).dp)
                                    )
                                }
                            }

                            Surface(
                                shape = CircleShape,
                                color = Color.Black.copy(alpha = 0.55f),
                                modifier = Modifier
                                    .size(btnSize)
                                    .clip(CircleShape)
                                    .clickable { ProductionFireTimerManager.resetTimerAndStart() }
                                    .testTag("fire_timer_pill_reset")
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.Default.Refresh,
                                        contentDescription = "Reiniciar",
                                        tint = Color.White,
                                        modifier = Modifier.size((15f * scale).dp)
                                    )
                                }
                            }

                            Surface(
                                shape = CircleShape,
                                color = Color.Black.copy(alpha = 0.55f),
                                modifier = Modifier
                                    .size(btnSize)
                                    .clip(CircleShape)
                                    .clickable { ProductionFireTimerManager.toggleMute() }
                                    .testTag("fire_timer_pill_mute")
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = if (isMuted) Icons.Default.VolumeOff else Icons.Default.VolumeUp,
                                        contentDescription = if (isMuted) "Activar sonido" else "Silenciar",
                                        tint = if (isMuted) Color(0xFFFCA5A5) else Color.White,
                                        modifier = Modifier.size((15f * scale).dp)
                                    )
                                }
                            }

                            Surface(
                                shape = CircleShape,
                                color = Color.Black.copy(alpha = 0.65f),
                                modifier = Modifier
                                    .size(btnSize)
                                    .clip(CircleShape)
                                    .clickable { ProductionFireTimerManager.closeAndStopPill() }
                                    .testTag("fire_timer_pill_close")
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.Default.Close,
                                        contentDescription = "Cerrar",
                                        tint = Color(0xFFFCA5A5),
                                        modifier = Modifier.size((15f * scale).dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }

            if (!hasOverlayPermission) {
                Surface(
                    shape = RoundedCornerShape(50),
                    color = Color(0xFF1E293B).copy(alpha = 0.95f),
                    border = BorderStroke(1.dp, Color(0xFF38BDF8)),
                    shadowElevation = 6.dp,
                    modifier = Modifier
                        .padding(top = 5.dp)
                        .clip(RoundedCornerShape(50))
                        .clickable { ProductionFireTimerManager.requestSystemOverlayPermission(context) }
                        .testTag("enable_system_overlay_chip")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Layers,
                            contentDescription = null,
                            tint = Color(0xFF38BDF8),
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = "Flotar sobre otras apps",
                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                            fontWeight = FontWeight.Bold,
                            color = Color.White
                        )
                    }
                }
            }

            AnimatedVisibility(
                visible = alertBanner != null,
                enter = fadeIn() + scaleIn(),
                exit = fadeOut() + scaleOut()
            ) {
                Surface(
                    shape = RoundedCornerShape(50),
                    color = if (isCompleted) preset.deepColor else preset.secondaryColor,
                    border = BorderStroke(1.5.dp, Color(0xFFFDE047)),
                    shadowElevation = 8.dp,
                    modifier = Modifier
                        .padding(top = 6.dp)
                        .clip(RoundedCornerShape(50))
                        .clickable { ProductionFireTimerManager.dismissAlertBanner() }
                        .testTag("fire_timer_alert_badge")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = alertBanner.orEmpty(),
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.ExtraBold,
                            color = Color.White
                        )
                        Text(
                            text = "OK",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Black,
                            color = Color(0xFFFDE047)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun StopwatchAscendingReadoutText(
    targetMinutes: Int,
    scaleFactor: Float = 1f,
    fontFamily: FontFamily = JetBrainsMonoFamily,
    isBold: Boolean = true,
    textColor: Color = Color.White
) {
    val elapsedSec = ProductionFireTimerManager.elapsedSeconds
    Row(
        verticalAlignment = Alignment.Bottom,
        horizontalArrangement = Arrangement.spacedBy(3.dp)
    ) {
        Text(
            text = ProductionFireTimerManager.formatStopwatchSeconds(elapsedSec),
            style = MaterialTheme.typography.titleMedium.copy(
                fontSize = (18f * scaleFactor).sp,
                lineHeight = (19f * scaleFactor).sp
            ),
            fontFamily = fontFamily,
            fontWeight = if (isBold) FontWeight.ExtraBold else FontWeight.Medium,
            color = textColor
        )
        Text(
            text = "/${String.format(Locale.US, "%02d:00", targetMinutes)}",
            style = MaterialTheme.typography.labelSmall.copy(fontSize = (10.5f * scaleFactor).sp),
            fontFamily = fontFamily,
            fontWeight = FontWeight.Bold,
            color = textColor.copy(alpha = 0.78f),
            modifier = Modifier.padding(bottom = 1.dp)
        )
    }
}

/**
 * Circular Time Selector Modal (1 to 15 minutes) triggered by the Production FAB or by tapping the pill.
 */
@Composable
fun ProductionTimerCircularSelectorModal() {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    LaunchedEffect(context) {
        ProductionFireTimerManager.attachContext(context)
    }

    DisposableEffect(lifecycleOwner, context) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                ProductionFireTimerManager.refreshOverlayPermissionState(context)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    if (!ProductionFireTimerManager.isSelectorModalOpen) return

    var selectedMinutes by remember(ProductionFireTimerManager.targetMinutes) {
        mutableIntStateOf(ProductionFireTimerManager.targetMinutes.coerceIn(1, 15))
    }
    val hasOverlayPermission = ProductionFireTimerManager.hasSystemOverlayPermission
    val swConfig by AppOperationalPreferences.stopwatchConfigFlow.collectAsState()
    val preset = swConfig.colorPreset

    Dialog(
        onDismissRequest = { ProductionFireTimerManager.closeSelectorModal() },
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .widthIn(max = 400.dp)
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .testTag("production_timer_circular_modal"),
            shape = RoundedCornerShape(28.dp),
            color = Color(0xFF14171F),
            border = BorderStroke(1.5.dp, preset.borderColor.copy(alpha = 0.55f)),
            shadowElevation = 20.dp
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 22.dp, vertical = 18.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                // Compact Header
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
                            color = preset.primaryColor.copy(alpha = 0.22f),
                            border = BorderStroke(1.dp, preset.borderColor),
                            modifier = Modifier.size(36.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Default.LocalFireDepartment,
                                    contentDescription = null,
                                    tint = preset.primaryColor,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                        Text(
                            text = "Cronómetro",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.ExtraBold,
                            color = Color.White
                        )
                    }

                    IconButton(
                        onClick = { ProductionFireTimerManager.closeSelectorModal() },
                        modifier = Modifier.size(32.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = "Cerrar",
                            tint = Color(0xFF9CA3AF)
                        )
                    }
                }

                if (!hasOverlayPermission) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = Color(0xFF1E293B),
                        border = BorderStroke(1.dp, Color(0xFF38BDF8)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .clickable {
                                ProductionFireTimerManager.requestSystemOverlayPermission(context)
                            }
                            .testTag("system_overlay_permission_card")
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Layers,
                                contentDescription = null,
                                tint = Color(0xFF38BDF8),
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = "Flotar sobre otras apps",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = Color.White
                            )
                        }
                    }
                }

                // Interactive Circular Dial (1..15 minutes)
                Box(
                    modifier = Modifier
                        .size(236.dp)
                        .testTag("circular_time_dial_selector"),
                    contentAlignment = Alignment.Center
                ) {
                    fun updateMinutesFromTouch(touchOffset: Offset, boxSizePx: Float) {
                        if (boxSizePx <= 0f) return
                        val cx = boxSizePx / 2f
                        val cy = boxSizePx / 2f
                        val dx = touchOffset.x - cx
                        val dy = touchOffset.y - cy
                        val dist = sqrt(dx * dx + dy * dy)
                        if (dist < boxSizePx * 0.16f) return
                        var degrees = Math.toDegrees(atan2(dy.toDouble(), dx.toDouble())).toFloat() + 90f
                        if (degrees < 0f) degrees += 360f
                        val rawStep = ((degrees / 360f) * 15f).roundToInt()
                        val minute = if (rawStep <= 0) 15 else rawStep.coerceIn(1, 15)
                        selectedMinutes = minute
                    }

                    Canvas(
                        modifier = Modifier
                            .fillMaxSize()
                            .pointerInput(Unit) {
                                detectTapGestures { offset ->
                                    updateMinutesFromTouch(offset, size.width.toFloat())
                                }
                            }
                            .pointerInput(Unit) {
                                detectDragGestures { change, _ ->
                                    change.consume()
                                    updateMinutesFromTouch(change.position, size.width.toFloat())
                                }
                            }
                    ) {
                        val strokeWidth = 18.dp.toPx()
                        val radius = (size.minDimension / 2f) - strokeWidth - 8.dp.toPx()
                        if (radius <= 4f) return@Canvas
                        val center = Offset(size.width / 2f, size.height / 2f)

                        drawCircle(
                            color = Color(0xFF1F2430),
                            radius = radius,
                            center = center,
                            style = Stroke(width = strokeWidth)
                        )

                        // 5-Minute marker on ring
                        val fiveMinAngleRad = Math.toRadians((5f / 15f) * 360.0 - 90.0)
                        val fiveMinPos = Offset(
                            x = center.x + (radius * cos(fiveMinAngleRad)).toFloat(),
                            y = center.y + (radius * sin(fiveMinAngleRad)).toFloat()
                        )
                        drawCircle(
                            color = preset.sparkColor.copy(alpha = 0.65f),
                            radius = 5.dp.toPx(),
                            center = fiveMinPos
                        )

                        val sweepAngle = (selectedMinutes.toFloat() / 15f) * 360f
                        drawArc(
                            brush = Brush.sweepGradient(
                                0.0f to preset.deepColor,
                                0.35f to preset.secondaryColor,
                                0.70f to preset.primaryColor,
                                1.0f to preset.sparkColor
                            ),
                            startAngle = -90f,
                            sweepAngle = sweepAngle,
                            useCenter = false,
                            topLeft = Offset(center.x - radius, center.y - radius),
                            size = Size(radius * 2f, radius * 2f),
                            style = Stroke(width = strokeWidth, cap = StrokeCap.Round)
                        )

                        for (m in 1..15) {
                            val angleDeg = (m.toFloat() / 15f) * 360f - 90f
                            val angleRad = Math.toRadians(angleDeg.toDouble())
                            val isMajor = (m % 5 == 0) || m == 1
                            val innerTickR = radius - strokeWidth * 0.85f
                            val outerTickR = radius - strokeWidth * (if (isMajor) 0.45f else 0.62f)
                            val startPt = Offset(
                                x = center.x + (innerTickR * cos(angleRad)).toFloat(),
                                y = center.y + (innerTickR * sin(angleRad)).toFloat()
                            )
                            val endPt = Offset(
                                x = center.x + (outerTickR * cos(angleRad)).toFloat(),
                                y = center.y + (outerTickR * sin(angleRad)).toFloat()
                            )
                            drawLine(
                                color = if (m <= selectedMinutes) preset.sparkColor else Color(0xFF4B5563),
                                start = startPt,
                                end = endPt,
                                strokeWidth = if (isMajor) 2.5.dp.toPx() else 1.5.dp.toPx(),
                                cap = StrokeCap.Round
                            )
                        }

                        val thumbAngleRad = Math.toRadians(sweepAngle.toDouble() - 90.0)
                        val thumbCenter = Offset(
                            x = center.x + (radius * cos(thumbAngleRad)).toFloat(),
                            y = center.y + (radius * sin(thumbAngleRad)).toFloat()
                        )
                        drawCircle(
                            color = preset.primaryColor.copy(alpha = 0.40f),
                            radius = 18.dp.toPx(),
                            center = thumbCenter
                        )
                        drawCircle(
                            color = preset.sparkColor,
                            radius = 11.dp.toPx(),
                            center = thumbCenter
                        )
                        drawCircle(
                            color = preset.secondaryColor,
                            radius = 5.dp.toPx(),
                            center = thumbCenter
                        )
                    }

                    // Clean Center Readout inside the Circle (no verbose labels)
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        Text(
                            text = String.format(Locale.US, "%02d:00", selectedMinutes),
                            style = MaterialTheme.typography.headlineLarge.copy(
                                fontSize = 38.sp,
                                fontWeight = FontWeight.Black
                            ),
                            fontFamily = swConfig.fontOption.composeFontFamily,
                            color = Color.White
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Surface(
                                shape = CircleShape,
                                color = Color(0xFF262B38),
                                border = BorderStroke(1.dp, Color(0xFF4B5563)),
                                modifier = Modifier
                                    .size(34.dp)
                                    .clip(CircleShape)
                                    .clickable {
                                        selectedMinutes = (selectedMinutes - 1).coerceIn(1, 15)
                                    }
                                    .testTag("timer_dial_minus_button")
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.Default.Remove,
                                        contentDescription = "Menos 1 minuto",
                                        tint = Color.White,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            }
                            Surface(
                                shape = CircleShape,
                                color = Color(0xFF262B38),
                                border = BorderStroke(1.dp, Color(0xFF4B5563)),
                                modifier = Modifier
                                    .size(34.dp)
                                    .clip(CircleShape)
                                    .clickable {
                                        selectedMinutes = (selectedMinutes + 1).coerceIn(1, 15)
                                    }
                                    .testTag("timer_dial_plus_button")
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.Default.Add,
                                        contentDescription = "Más 1 minuto",
                                        tint = Color.White,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            }
                        }
                    }
                }

                // Quick Preset Chips (1, 5, 10, 12, 15 min)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    listOf(1, 5, 10, 12, 15).forEach { presetMin ->
                        val isSelected = selectedMinutes == presetMin
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = if (isSelected) preset.secondaryColor else Color(0xFF1F2430),
                            border = BorderStroke(
                                1.dp,
                                if (isSelected) preset.sparkColor else Color(0xFF374151)
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(10.dp))
                                .clickable { selectedMinutes = presetMin }
                                .testTag("timer_preset_chip_$presetMin")
                        ) {
                            Text(
                                text = "${presetMin}m",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.ExtraBold,
                                color = if (isSelected) Color.White else Color(0xFFD1D5DB),
                                textAlign = TextAlign.Center,
                                modifier = Modifier.padding(vertical = 8.dp)
                            )
                        }
                    }
                }

                // Action Buttons
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (ProductionFireTimerManager.isPillVisible) {
                        TextButton(
                            onClick = {
                                ProductionFireTimerManager.closeAndStopPill()
                                ProductionFireTimerManager.closeSelectorModal()
                            },
                            modifier = Modifier.weight(0.9f)
                        ) {
                            Text(
                                text = "Apagar",
                                color = Color(0xFFFCA5A5),
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }

                    Button(
                        onClick = {
                            ProductionFireTimerManager.startNewTimer(selectedMinutes)
                        },
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = preset.secondaryColor,
                            contentColor = Color.White
                        ),
                        modifier = Modifier
                            .weight(1.6f)
                            .height(48.dp)
                            .testTag("start_fire_stopwatch_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.LocalFireDepartment,
                            contentDescription = null,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Iniciar",
                            fontWeight = FontWeight.ExtraBold
                        )
                    }
                }
            }
        }
    }
}
