package com.example.ui.components

import android.animation.Animator
import android.animation.AnimatorListenerAdapter
import android.animation.ValueAnimator
import android.app.PendingIntent
import android.app.Service
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.ServiceInfo
import android.graphics.Canvas as AndroidCanvas
import android.graphics.Color as AndroidColor
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path as AndroidPath
import android.graphics.PixelFormat
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.text.InputType
import android.util.TypedValue
import android.view.Gravity
import android.view.HapticFeedbackConstants
import android.view.KeyEvent
import android.view.MotionEvent
import android.view.View
import android.view.ViewConfiguration
import android.view.WindowManager
import android.view.animation.DecelerateInterpolator
import android.view.animation.OvershootInterpolator
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InputMethodManager
import android.widget.EditText
import android.widget.FrameLayout
import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.unit.dp
import androidx.core.app.NotificationCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import com.example.MainActivity
import com.example.R
import com.example.assistant.QuickCommandFloatingIconStyle
import com.example.assistant.QuickCommandNotificationManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * Foreground Service + WindowManager controller that keeps the redesigned floating command icon
 * visible ONLY over other applications and the phone's Home screen (automatically hidden while
 * our application is open in the foreground).
 */
class QuickCommandFloatingPlaneService : Service() {

    private var screenStateReceiver: BroadcastReceiver? = null

    override fun onCreate() {
        super.onCreate()
        registerScreenOnReceiver()
        startForegroundSafely()
        if (QuickCommandNotificationManager.isEnabled(this) &&
            QuickCommandNotificationManager.canDrawSystemOverlay(this)
        ) {
            if (QuickCommandNotificationManager.isAppInForeground ||
                QuickCommandNotificationManager.isTemporarilyDismissedUntilScreenOn
            ) {
                detachGlobalWindowOverlay()
            } else {
                attachGlobalWindowOverlayIfPermitted(this)
            }
        } else {
            detachGlobalWindowOverlay()
            stopSelf()
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        startForegroundSafely()
        if (QuickCommandNotificationManager.isEnabled(this) &&
            QuickCommandNotificationManager.canDrawSystemOverlay(this)
        ) {
            if (QuickCommandNotificationManager.isAppInForeground ||
                QuickCommandNotificationManager.isTemporarilyDismissedUntilScreenOn
            ) {
                detachGlobalWindowOverlay()
            } else {
                attachGlobalWindowOverlayIfPermitted(this)
            }
        } else {
            detachGlobalWindowOverlay()
            stopSelf()
            return START_NOT_STICKY
        }
        return START_STICKY
    }

    override fun onDestroy() {
        unregisterScreenOnReceiver()
        detachGlobalWindowOverlay()
        super.onDestroy()
    }

    private fun registerScreenOnReceiver() {
        if (screenStateReceiver != null) return
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(context: Context?, intent: Intent?) {
                val action = intent?.action ?: return
                if (action == Intent.ACTION_SCREEN_ON || action == Intent.ACTION_USER_PRESENT) {
                    QuickCommandNotificationManager.restoreAfterScreenOn(this@QuickCommandFloatingPlaneService)
                }
            }
        }
        val filter = IntentFilter().apply {
            addAction(Intent.ACTION_SCREEN_ON)
            addAction(Intent.ACTION_USER_PRESENT)
        }
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                registerReceiver(receiver, filter, Context.RECEIVER_NOT_EXPORTED)
            } else {
                @Suppress("UnspecifiedRegisterReceiverFlag")
                registerReceiver(receiver, filter)
            }
            screenStateReceiver = receiver
        } catch (_: Throwable) {
        }
    }

    private fun unregisterScreenOnReceiver() {
        val receiver = screenStateReceiver ?: return
        screenStateReceiver = null
        try {
            unregisterReceiver(receiver)
        } catch (_: Throwable) {
        }
    }

    override fun onBind(intent: Intent?): IBinder? = null

    private fun startForegroundSafely() {
        try {
            QuickCommandNotificationManager.ensureOverlayForegroundChannel(this)
            val openAppIntent = Intent(this, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or
                    Intent.FLAG_ACTIVITY_SINGLE_TOP or
                    Intent.FLAG_ACTIVITY_CLEAR_TOP
            }
            val pendingIntent = PendingIntent.getActivity(
                this,
                QuickCommandNotificationManager.NOTIFICATION_ID_OVERLAY_FGS,
                openAppIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            val notification = NotificationCompat.Builder(
                this,
                QuickCommandNotificationManager.OVERLAY_FGS_CHANNEL_ID
            )
                .setSmallIcon(R.drawable.ic_quick_command_bar)
                .setContentTitle("Botón Flotante de Comandos Activo")
                .setContentText("Disponible al salir de la aplicación sobre otras apps.")
                .setPriority(NotificationCompat.PRIORITY_LOW)
                .setOngoing(true)
                .setSilent(true)
                .setContentIntent(pendingIntent)
                .build()

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                startForeground(
                    QuickCommandNotificationManager.NOTIFICATION_ID_OVERLAY_FGS,
                    notification,
                    ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE
                )
            } else {
                startForeground(
                    QuickCommandNotificationManager.NOTIFICATION_ID_OVERLAY_FGS,
                    notification
                )
            }
        } catch (_: Throwable) {
        }
    }

    companion object {
        const val ACTION_SHOW_OR_UPDATE_PLANE_OVERLAY =
            "com.example.ACTION_SHOW_OR_UPDATE_PLANE_OVERLAY"

        private val mainThreadHandler = Handler(Looper.getMainLooper())
        private val allAddedOverlayViews =
            java.util.concurrent.CopyOnWriteArrayList<QuickCommandSystemOverlayPlaneView>()

        @Volatile
        private var activeWindowManager: WindowManager? = null

        @Volatile
        private var activeOverlayView: QuickCommandSystemOverlayPlaneView? = null

        @Volatile
        private var activeLayoutParams: WindowManager.LayoutParams? = null

        @Synchronized
        fun attachGlobalWindowOverlayIfPermitted(context: Context) {
            val appCtx = context.applicationContext
            if (Looper.myLooper() != Looper.getMainLooper()) {
                mainThreadHandler.post { attachGlobalWindowOverlayIfPermitted(appCtx) }
                return
            }

            // Never show the floating icon while the application itself is open in the foreground
            // or while the user temporarily dismissed it until the next screen turn-on.
            if (QuickCommandNotificationManager.isAppInForeground ||
                QuickCommandNotificationManager.isTemporarilyDismissedUntilScreenOn ||
                !QuickCommandNotificationManager.isEnabled(appCtx) ||
                !QuickCommandNotificationManager.canDrawSystemOverlay(appCtx)
            ) {
                detachGlobalWindowOverlay()
                return
            }

            val existing = activeOverlayView
            if (existing != null) {
                QuickCommandNotificationManager.setSystemOverlayAttached(true)
                existing.invalidate()
                return
            }

            try {
                val wm = appCtx.getSystemService(Context.WINDOW_SERVICE) as? WindowManager ?: return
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
                val collapsedSizePx = (58f * density).roundToInt()

                val defaultX = (dm.widthPixels - collapsedSizePx - (16f * density).roundToInt())
                    .coerceAtLeast(0)
                val defaultY = (dm.heightPixels * 0.62f).roundToInt()
                    .coerceIn(0, (dm.heightPixels - collapsedSizePx).coerceAtLeast(0))

                if (QuickCommandNotificationManager.systemWindowX == Int.MIN_VALUE) {
                    QuickCommandNotificationManager.systemWindowX = defaultX
                }
                if (QuickCommandNotificationManager.systemWindowY == Int.MIN_VALUE) {
                    QuickCommandNotificationManager.systemWindowY = defaultY
                }

                @Suppress("DEPRECATION")
                val windowType = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
                } else {
                    WindowManager.LayoutParams.TYPE_PHONE
                }

                val params = WindowManager.LayoutParams(
                    collapsedSizePx,
                    collapsedSizePx,
                    windowType,
                    WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                        WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                        WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL,
                    PixelFormat.TRANSLUCENT
                ).apply {
                    gravity = Gravity.TOP or Gravity.START
                    x = QuickCommandNotificationManager.systemWindowX
                    y = QuickCommandNotificationManager.systemWindowY
                }

                val overlayView = QuickCommandSystemOverlayPlaneView(
                    context = appCtx,
                    windowManager = wm,
                    windowLayoutParams = params
                )
                wm.addView(overlayView, params)
                allAddedOverlayViews.add(overlayView)
                activeWindowManager = wm
                activeOverlayView = overlayView
                activeLayoutParams = params
                QuickCommandNotificationManager.setSystemOverlayAttached(true)
            } catch (_: Throwable) {
                QuickCommandNotificationManager.setSystemOverlayAttached(false)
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
            QuickCommandNotificationManager.setSystemOverlayAttached(false)
            view?.hideDismissZoneImmediately()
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

        fun invalidateActiveOverlayIcon() {
            activeOverlayView?.invalidate()
        }

        fun expandOverlayFromExternalRequest() {
            activeOverlayView?.expandToInputBar()
        }

        fun resetOverlayPositionToDefault(context: Context) {
            val view = activeOverlayView ?: return
            view.resetToDefaultScreenPosition(context)
        }
    }
}

/**
 * Hardware-accelerated system overlay view (`TYPE_APPLICATION_OVERLAY`) that renders the redesigned
 * floating command icon over other applications:
 * - Static in collapsed state (zero idle animation).
 * - Renders the user-selected icon preset from [QuickCommandFloatingIconStyle] (default: [QuickCommandFloatingIconStyle.BOLT_COMMAND]).
 * - 100% fluid 1:1 finger dragging across the entire screen via raw touch coordinates.
 * - Tapping smoothly expands the capsule bar in place with an embedded EditText & immediate keyboard focus.
 * - Submitting a command plays the full registration complete animation (emerald wave, stroke checkmark,
 *   shockwave ring + radial particles) and smoothly contracts back to the static floating icon.
 */
internal class QuickCommandSystemOverlayPlaneView(
    context: Context,
    private val windowManager: WindowManager,
    private val windowLayoutParams: WindowManager.LayoutParams
) : FrameLayout(context) {

    private enum class OverlayPhase {
        COLLAPSED,
        EXPANDED_INPUT,
        SENDING,
        REGISTERED_SUCCESS,
        ERROR_FEEDBACK
    }

    private val density = resources.displayMetrics.density
    private val scaledDensity = resources.displayMetrics.scaledDensity
    private val touchSlop = ViewConfiguration.get(context).scaledTouchSlop.toFloat().coerceAtLeast(6f * density)
    private val overlayScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    private val collapsedSizePx = (58f * density).roundToInt()
    private val barHeightPx = (58f * density).roundToInt()

    private var phase: OverlayPhase = OverlayPhase.COLLAPSED
    private var expandFraction: Float = 0f
    private var registrationProgress: Float = 0f
    private var successHeadline: String = ""
    private var successDetail: String = ""
    private var errorText: String = ""

    private var savedCollapsedX: Int = windowLayoutParams.x
    private var savedCollapsedY: Int = windowLayoutParams.y

    private var activeMorphAnimator: ValueAnimator? = null
    private var activeSuccessAnimator: ValueAnimator? = null

    private val capsuleRect = RectF()
    private val innerBezelRect = RectF()
    private val sendBtnBounds = RectF()
    private val closeBtnBounds = RectF()
    private val vaultRect = RectF()

    private val primaryPath = AndroidPath()
    private val secondaryPath = AndroidPath()
    private val accentPath = AndroidPath()
    private val checkmarkPath = AndroidPath()

    private val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
    }
    private val specularPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
    }
    private val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 1.8f * density
    }
    private val innerRingPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 1.1f * density
    }
    private val iconFillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
        color = AndroidColor.WHITE
    }
    private val iconAccentFillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
    }
    private val actionCirclePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
    }
    private val iconStrokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 2.3f * density
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
        color = AndroidColor.WHITE
    }
    private val headlineTextPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        textSize = 13.5f * scaledDensity
        color = AndroidColor.parseColor("#ECFDF5")
    }
    private val detailTextPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
        textSize = 12f * scaledDensity
        color = AndroidColor.parseColor("#A7F3D0")
    }
    private val burstPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
    }
    private val ringPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
    }

    private val commandEditText: EditText = EditText(context).apply {
        background = null
        setTextColor(AndroidColor.parseColor("#F8FAFC"))
        setTextSize(TypedValue.COMPLEX_UNIT_SP, 15f)
        setSingleLine(true)
        maxLines = 1
        inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_CAP_SENTENCES
        imeOptions = EditorInfo.IME_ACTION_SEND or EditorInfo.IME_FLAG_NO_EXTRACT_UI
        setPadding(0, 0, 0, 0)
        visibility = View.GONE
        setOnEditorActionListener { _, actionId, event ->
            val isSendKey = actionId == EditorInfo.IME_ACTION_SEND ||
                actionId == EditorInfo.IME_ACTION_DONE ||
                (event != null && event.keyCode == KeyEvent.KEYCODE_ENTER && event.action == KeyEvent.ACTION_DOWN)
            if (isSendKey) {
                submitTypedCommand()
                true
            } else {
                false
            }
        }
    }

    private var downRawX = 0f
    private var downRawY = 0f
    private var initialWindowX = 0
    private var initialWindowY = 0
    private var isDragging = false
    private var isOverDismissZone = false
    private var dismissZoneView: QuickCommandDismissZoneView? = null

    init {
        setWillNotDraw(false)
        clipChildren = false
        clipToPadding = false

        val leftMarginPx = (48f * density).roundToInt()
        val rightMarginPx = (54f * density).roundToInt()
        val editParams = LayoutParams(
            LayoutParams.MATCH_PARENT,
            LayoutParams.MATCH_PARENT
        ).apply {
            gravity = Gravity.CENTER_VERTICAL
            marginStart = leftMarginPx
            marginEnd = rightMarginPx
        }
        addView(commandEditText, editParams)
    }

    private fun computeExpandedWidthPx(): Int {
        val dm = resources.displayMetrics
        val marginPx = (24f * density).roundToInt()
        val maxBarPx = (460f * density).roundToInt()
        return (dm.widthPixels - marginPx).coerceIn((280f * density).roundToInt(), maxBarPx)
    }

    fun resetToDefaultScreenPosition(ctx: Context) {
        val dm = ctx.resources.displayMetrics
        val defaultX = (dm.widthPixels - collapsedSizePx - (16f * density).roundToInt()).coerceAtLeast(0)
        val defaultY = (dm.heightPixels * 0.62f).roundToInt()
            .coerceIn(0, (dm.heightPixels - collapsedSizePx).coerceAtLeast(0))
        savedCollapsedX = defaultX
        savedCollapsedY = defaultY
        QuickCommandNotificationManager.saveSystemWindowPosition(ctx, defaultX, defaultY)
        if (phase == OverlayPhase.COLLAPSED) {
            windowLayoutParams.x = defaultX
            windowLayoutParams.y = defaultY
            try {
                windowManager.updateViewLayout(this, windowLayoutParams)
            } catch (_: Throwable) {
            }
        }
    }

    fun expandToInputBar() {
        if (phase != OverlayPhase.COLLAPSED) return
        activeMorphAnimator?.cancel()
        activeSuccessAnimator?.cancel()

        savedCollapsedX = windowLayoutParams.x
        savedCollapsedY = windowLayoutParams.y

        phase = OverlayPhase.EXPANDED_INPUT
        QuickCommandNotificationManager.setExpanded(true)

        val dm = resources.displayMetrics
        val targetWidth = computeExpandedWidthPx()
        val targetX = ((dm.widthPixels - targetWidth) / 2).coerceAtLeast(0)
        val targetY = savedCollapsedY.coerceIn(
            (48f * density).roundToInt(),
            (dm.heightPixels * 0.48f).roundToInt().coerceAtLeast((56f * density).roundToInt())
        )

        windowLayoutParams.flags = WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
            WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or
            WindowManager.LayoutParams.FLAG_WATCH_OUTSIDE_TOUCH
        windowLayoutParams.softInputMode = WindowManager.LayoutParams.SOFT_INPUT_STATE_ALWAYS_VISIBLE or
            WindowManager.LayoutParams.SOFT_INPUT_ADJUST_PAN

        val startW = windowLayoutParams.width
        val startX = windowLayoutParams.x
        val startY = windowLayoutParams.y

        activeMorphAnimator = ValueAnimator.ofFloat(0f, 1f).apply {
            duration = 260L
            interpolator = OvershootInterpolator(0.55f)
            addUpdateListener { anim ->
                val f = (anim.animatedValue as Float).coerceIn(0f, 1f)
                expandFraction = f
                windowLayoutParams.width = (startW + (targetWidth - startW) * f).roundToInt()
                windowLayoutParams.height = barHeightPx
                windowLayoutParams.x = (startX + (targetX - startX) * f).roundToInt()
                windowLayoutParams.y = (startY + (targetY - startY) * f).roundToInt()
                try {
                    windowManager.updateViewLayout(this@QuickCommandSystemOverlayPlaneView, windowLayoutParams)
                } catch (_: Throwable) {
                }
                invalidate()
            }
            addListener(object : AnimatorListenerAdapter() {
                override fun onAnimationEnd(animation: Animator) {
                    if (phase == OverlayPhase.EXPANDED_INPUT) {
                        commandEditText.visibility = View.VISIBLE
                        commandEditText.requestFocus()
                        postDelayed({
                            try {
                                commandEditText.requestFocus()
                                val imm = context.getSystemService(Context.INPUT_METHOD_SERVICE) as? InputMethodManager
                                imm?.showSoftInput(commandEditText, InputMethodManager.SHOW_IMPLICIT)
                            } catch (_: Throwable) {
                            }
                        }, 35L)
                    }
                }
            })
            start()
        }
    }

    fun collapseToFloatingIcon() {
        if (phase == OverlayPhase.COLLAPSED) return
        activeMorphAnimator?.cancel()
        activeSuccessAnimator?.cancel()

        hideKeyboard()
        commandEditText.setText("")
        commandEditText.visibility = View.GONE
        QuickCommandNotificationManager.setExpanded(false)

        windowLayoutParams.flags = WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
            WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
            WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL

        val startW = windowLayoutParams.width
        val startX = windowLayoutParams.x
        val startY = windowLayoutParams.y
        val targetW = collapsedSizePx
        val targetX = savedCollapsedX
        val targetY = savedCollapsedY

        phase = OverlayPhase.COLLAPSED

        activeMorphAnimator = ValueAnimator.ofFloat(1f, 0f).apply {
            duration = 250L
            interpolator = DecelerateInterpolator(1.4f)
            addUpdateListener { anim ->
                val f = (anim.animatedValue as Float).coerceIn(0f, 1f)
                expandFraction = f
                windowLayoutParams.width = (targetW + (startW - targetW) * f).roundToInt()
                windowLayoutParams.height = collapsedSizePx
                windowLayoutParams.x = (targetX + (startX - targetX) * f).roundToInt()
                windowLayoutParams.y = (targetY + (startY - targetY) * f).roundToInt()
                try {
                    windowManager.updateViewLayout(this@QuickCommandSystemOverlayPlaneView, windowLayoutParams)
                } catch (_: Throwable) {
                }
                invalidate()
            }
            start()
        }
    }

    private fun hideKeyboard() {
        try {
            val imm = context.getSystemService(Context.INPUT_METHOD_SERVICE) as? InputMethodManager
            imm?.hideSoftInputFromWindow(commandEditText.windowToken, 0)
            commandEditText.clearFocus()
        } catch (_: Throwable) {
        }
    }

    private fun submitTypedCommand() {
        val rawText = commandEditText.text?.toString()?.trim().orEmpty()
        if (rawText.isBlank() || phase != OverlayPhase.EXPANDED_INPUT) return

        hideKeyboard()
        commandEditText.visibility = View.GONE
        phase = OverlayPhase.SENDING
        invalidate()

        overlayScope.launch {
            val outcome = withContext(Dispatchers.IO) {
                QuickCommandNotificationManager.executeCommandDirect(
                    context = context,
                    rawCommandText = rawText
                )
            }

            if (!outcome.isError) {
                successHeadline = QuickCommandNotificationManager.resolveSuccessAnimatedTitle(outcome)
                successDetail = QuickCommandNotificationManager.buildSingleLineBoxFeedback(outcome)
                phase = OverlayPhase.REGISTERED_SUCCESS
                registrationProgress = 0f

                activeSuccessAnimator?.cancel()
                activeSuccessAnimator = ValueAnimator.ofFloat(0f, 1f).apply {
                    duration = 720L
                    interpolator = DecelerateInterpolator()
                    addUpdateListener { anim ->
                        registrationProgress = (anim.animatedValue as Float).coerceIn(0f, 1f)
                        invalidate()
                    }
                    start()
                }
                delay(1250L)
                collapseToFloatingIcon()
            } else {
                errorText = QuickCommandNotificationManager.buildSingleLineBoxFeedback(outcome)
                phase = OverlayPhase.ERROR_FEEDBACK
                invalidate()
                delay(1600L)
                if (phase == OverlayPhase.ERROR_FEEDBACK) {
                    phase = OverlayPhase.EXPANDED_INPUT
                    commandEditText.visibility = View.VISIBLE
                    commandEditText.requestFocus()
                    invalidate()
                }
            }
        }
    }

    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        if (event.keyCode == KeyEvent.KEYCODE_BACK && event.action == KeyEvent.ACTION_UP) {
            if (phase != OverlayPhase.COLLAPSED && phase != OverlayPhase.SENDING) {
                collapseToFloatingIcon()
                return true
            }
        }
        return super.dispatchKeyEvent(event)
    }

    override fun onDraw(canvas: AndroidCanvas) {
        super.onDraw(canvas)
        val w = width.toFloat()
        val h = height.toFloat()
        if (w <= 10f || h <= 10f) return

        val style = QuickCommandNotificationManager.getSelectedIconStyle(context)
        val topStyleColor = AndroidColor.parseColor(style.topColorHex)
        val bottomStyleColor = AndroidColor.parseColor(style.bottomColorHex)
        val ringStyleColor = AndroidColor.parseColor(style.ringColorHex)

        val inset = 1.6f * density
        capsuleRect.set(inset, inset, w - inset, h - inset)
        val cornerR = h / 2f

        // 1. Capsule / Circular Floating Orb Background
        when (phase) {
            OverlayPhase.REGISTERED_SUCCESS -> {
                bgPaint.shader = LinearGradient(
                    0f, 0f, w, h,
                    AndroidColor.parseColor("#047857"),
                    AndroidColor.parseColor("#064E3B"),
                    Shader.TileMode.CLAMP
                )
                borderPaint.color = AndroidColor.parseColor("#34D399")
            }
            OverlayPhase.ERROR_FEEDBACK -> {
                bgPaint.shader = LinearGradient(
                    0f, 0f, w, h,
                    AndroidColor.parseColor("#7F1D1D"),
                    AndroidColor.parseColor("#450A0A"),
                    Shader.TileMode.CLAMP
                )
                borderPaint.color = AndroidColor.parseColor("#F87171")
            }
            OverlayPhase.EXPANDED_INPUT, OverlayPhase.SENDING -> {
                bgPaint.shader = LinearGradient(
                    0f, 0f, w, h,
                    AndroidColor.parseColor("#1E293B"),
                    AndroidColor.parseColor("#0F172A"),
                    Shader.TileMode.CLAMP
                )
                borderPaint.color = ringStyleColor
            }
            OverlayPhase.COLLAPSED -> {
                bgPaint.shader = LinearGradient(
                    0f, 0f, w, h,
                    topStyleColor,
                    bottomStyleColor,
                    Shader.TileMode.CLAMP
                )
                borderPaint.color = ringStyleColor
            }
        }

        canvas.drawRoundRect(capsuleRect, cornerR, cornerR, bgPaint)
        canvas.drawRoundRect(capsuleRect, cornerR, cornerR, borderPaint)

        // 2. Render Phase-Specific Foreground
        when (phase) {
            OverlayPhase.COLLAPSED -> {
                if (expandFraction < 0.25f) {
                    // Static multi-layered vector icon (ZERO idle animation)
                    specularPaint.shader = RadialGradient(
                        w * 0.28f,
                        h * 0.24f,
                        w * 0.56f,
                        AndroidColor.parseColor("#45FFFFFF"),
                        AndroidColor.TRANSPARENT,
                        Shader.TileMode.CLAMP
                    )
                    canvas.drawCircle(w / 2f, h / 2f, cornerR - inset, specularPaint)

                    // Subtle inner precision bezel ring
                    val innerInset = 5.2f * density
                    innerBezelRect.set(innerInset, innerInset, w - innerInset, h - innerInset)
                    innerRingPaint.color = AndroidColor.parseColor("#33FFFFFF")
                    canvas.drawRoundRect(innerBezelRect, (h - innerInset * 2f) / 2f, (h - innerInset * 2f) / 2f, innerRingPaint)

                    drawFloatingStyleEmblem(
                        canvas = canvas,
                        style = style,
                        cx = w / 2f,
                        cy = h / 2f,
                        iconSize = 26f * density
                    )
                }
            }

            OverlayPhase.EXPANDED_INPUT, OverlayPhase.SENDING -> {
                val centerY = h / 2f

                // Left Close (X) Button
                val closeCx = 24f * density
                val closeR = 15f * density
                closeBtnBounds.set(closeCx - closeR, centerY - closeR, closeCx + closeR, centerY + closeR)
                actionCirclePaint.shader = null
                actionCirclePaint.color = AndroidColor.parseColor("#1AFFFFFF")
                canvas.drawCircle(closeCx, centerY, closeR, actionCirclePaint)

                iconStrokePaint.color = AndroidColor.parseColor("#94A3B8")
                iconStrokePaint.strokeWidth = 1.9f * density
                val xHalf = 4.6f * density
                canvas.drawLine(closeCx - xHalf, centerY - xHalf, closeCx + xHalf, centerY + xHalf, iconStrokePaint)
                canvas.drawLine(closeCx + xHalf, centerY - xHalf, closeCx - xHalf, centerY + xHalf, iconStrokePaint)

                // Right Send Action Button styled with the active icon preset gradient & emblem
                val sendR = 20f * density
                val sendCx = w - 8f * density - sendR
                sendBtnBounds.set(sendCx - sendR, centerY - sendR, sendCx + sendR, centerY + sendR)
                actionCirclePaint.shader = LinearGradient(
                    sendCx - sendR,
                    centerY - sendR,
                    sendCx + sendR,
                    centerY + sendR,
                    topStyleColor,
                    bottomStyleColor,
                    Shader.TileMode.CLAMP
                )
                canvas.drawCircle(sendCx, centerY, sendR, actionCirclePaint)

                drawFloatingStyleEmblem(
                    canvas = canvas,
                    style = style,
                    cx = sendCx,
                    cy = centerY,
                    iconSize = 20f * density
                )
            }

            OverlayPhase.REGISTERED_SUCCESS -> {
                val p = registrationProgress
                val centerY = h / 2f
                val badgeCx = 28f * density
                val badgeR = 17f * density

                val maxRingR = 42f * density
                ringPaint.color = AndroidColor.argb(
                    ((1f - p) * 190).roundToInt().coerceIn(0, 255),
                    110, 231, 183
                )
                ringPaint.strokeWidth = (3f * density * (1f - p * 0.5f)).coerceAtLeast(1f)
                canvas.drawCircle(badgeCx, centerY, maxRingR * p, ringPaint)

                val particleCount = 10
                burstPaint.color = AndroidColor.argb(
                    ((1f - p) * 235).roundToInt().coerceIn(0, 255),
                    167, 243, 208
                )
                for (i in 0 until particleCount) {
                    val angleRad = Math.toRadians(i * (360.0 / particleCount))
                    val dist = (12f * density) + (28f * density * p)
                    val px = badgeCx + (cos(angleRad) * dist).toFloat()
                    val py = centerY + (sin(angleRad) * dist).toFloat()
                    val pRadius = (3.1f * density * (1f - p * 0.4f)).coerceAtLeast(1f)
                    canvas.drawCircle(px, py, pRadius, burstPaint)
                }

                actionCirclePaint.shader = null
                actionCirclePaint.color = AndroidColor.parseColor("#10B981")
                canvas.drawCircle(badgeCx, centerY, badgeR, actionCirclePaint)

                val checkProg = (p * 1.45f).coerceIn(0f, 1f)
                drawProgressiveCheckmark(
                    canvas = canvas,
                    cx = badgeCx,
                    cy = centerY,
                    size = 18f * density,
                    progress = checkProg
                )

                val textX = badgeCx + badgeR + 10f * density
                canvas.drawText(successHeadline, textX, centerY - 3f * density, headlineTextPaint)
                if (successDetail.isNotBlank()) {
                    canvas.drawText(successDetail, textX, centerY + 13f * density, detailTextPaint)
                }
            }

            OverlayPhase.ERROR_FEEDBACK -> {
                val centerY = h / 2f
                val textY = centerY - ((headlineTextPaint.descent() + headlineTextPaint.ascent()) / 2f)
                canvas.drawText(errorText, 18f * density, textY, headlineTextPaint)
            }
        }
    }

    private fun drawFloatingStyleEmblem(
        canvas: AndroidCanvas,
        style: QuickCommandFloatingIconStyle,
        cx: Float,
        cy: Float,
        iconSize: Float
    ) {
        val left = cx - iconSize / 2f
        val top = cy - iconSize / 2f
        val w = iconSize
        val h = iconSize

        iconFillPaint.color = AndroidColor.WHITE
        iconAccentFillPaint.color = AndroidColor.parseColor(style.ringColorHex)
        iconStrokePaint.color = AndroidColor.WHITE

        when (style) {
            QuickCommandFloatingIconStyle.BOLT_COMMAND -> {
                // High-craft Lightning Bolt + Quick Spark (+)
                primaryPath.reset()
                primaryPath.moveTo(left + w * 0.56f, top + h * 0.06f)
                primaryPath.lineTo(left + w * 0.18f, top + h * 0.54f)
                primaryPath.lineTo(left + w * 0.47f, top + h * 0.54f)
                primaryPath.lineTo(left + w * 0.36f, top + h * 0.94f)
                primaryPath.lineTo(left + w * 0.82f, top + h * 0.42f)
                primaryPath.lineTo(left + w * 0.52f, top + h * 0.42f)
                primaryPath.close()
                canvas.drawPath(primaryPath, iconFillPaint)

                // Top-right spark cross
                iconStrokePaint.strokeWidth = 1.8f * density
                val spX = left + w * 0.80f
                val spY = top + h * 0.20f
                val spR = w * 0.09f
                canvas.drawLine(spX - spR, spY, spX + spR, spY, iconStrokePaint)
                canvas.drawLine(spX, spY - spR, spX, spY + spR, iconStrokePaint)
            }

            QuickCommandFloatingIconStyle.EMERALD_COIN -> {
                // Diamond inner frame + Bold Financial '$' Emblem
                iconStrokePaint.strokeWidth = 2.0f * density
                canvas.drawCircle(cx, cy, w * 0.42f, iconStrokePaint)

                // Vertical '$' stem
                iconStrokePaint.strokeWidth = 2.2f * density
                canvas.drawLine(cx, top + h * 0.20f, cx, top + h * 0.80f, iconStrokePaint)

                // 'S' curve of '$'
                primaryPath.reset()
                primaryPath.moveTo(left + w * 0.64f, top + h * 0.33f)
                primaryPath.cubicTo(
                    left + w * 0.34f, top + h * 0.22f,
                    left + w * 0.30f, top + h * 0.48f,
                    cx, cy
                )
                primaryPath.cubicTo(
                    left + w * 0.70f, top + h * 0.52f,
                    left + w * 0.66f, top + h * 0.78f,
                    left + w * 0.36f, top + h * 0.67f
                )
                canvas.drawPath(primaryPath, iconStrokePaint)
            }

            QuickCommandFloatingIconStyle.SMART_TERMINAL -> {
                // Terminal command chevron '>_'
                iconStrokePaint.strokeWidth = 2.5f * density
                primaryPath.reset()
                primaryPath.moveTo(left + w * 0.18f, top + h * 0.28f)
                primaryPath.lineTo(left + w * 0.46f, cy)
                primaryPath.lineTo(left + w * 0.18f, top + h * 0.72f)
                canvas.drawPath(primaryPath, iconStrokePaint)

                // Glowing underscore bar
                iconStrokePaint.color = AndroidColor.parseColor(style.ringColorHex)
                canvas.drawLine(
                    left + w * 0.52f,
                    top + h * 0.72f,
                    left + w * 0.84f,
                    top + h * 0.72f,
                    iconStrokePaint
                )
            }

            QuickCommandFloatingIconStyle.GOLD_VAULT -> {
                // Executive Wallet / Vault body + clasp
                iconStrokePaint.strokeWidth = 2.1f * density
                vaultRect.set(
                    left + w * 0.14f,
                    top + h * 0.24f,
                    left + w * 0.86f,
                    top + h * 0.78f
                )
                canvas.drawRoundRect(vaultRect, 4.5f * density, 4.5f * density, iconStrokePaint)

                // Clasp flap on right
                val claspRect = RectF(
                    left + w * 0.58f,
                    top + h * 0.41f,
                    left + w * 0.88f,
                    top + h * 0.61f
                )
                canvas.drawRoundRect(claspRect, 3.5f * density, 3.5f * density, iconFillPaint)
            }

            QuickCommandFloatingIconStyle.DELTA_PULSE -> {
                // Streamlined futuristic Delta Wing arrow
                val noseX = left + w * 0.88f
                val noseY = top + h * 0.16f
                val leftWingX = left + w * 0.10f
                val leftWingY = top + h * 0.46f
                val centerNotchX = left + w * 0.40f
                val centerNotchY = top + h * 0.58f
                val bottomWingX = left + w * 0.68f
                val bottomWingY = top + h * 0.88f

                primaryPath.reset()
                primaryPath.moveTo(noseX, noseY)
                primaryPath.lineTo(leftWingX, leftWingY)
                primaryPath.lineTo(centerNotchX, centerNotchY)
                primaryPath.close()
                canvas.drawPath(primaryPath, iconFillPaint)

                secondaryPath.reset()
                secondaryPath.moveTo(noseX, noseY)
                secondaryPath.lineTo(centerNotchX, centerNotchY)
                secondaryPath.lineTo(bottomWingX, bottomWingY)
                secondaryPath.close()
                canvas.drawPath(secondaryPath, iconAccentFillPaint)
            }

            QuickCommandFloatingIconStyle.CRIMSON_PEN -> {
                // Precision Pen / Stylus Nib + Ledger baseline
                iconStrokePaint.strokeWidth = 2.2f * density
                primaryPath.reset()
                primaryPath.moveTo(left + w * 0.68f, top + h * 0.16f)
                primaryPath.lineTo(left + w * 0.84f, top + h * 0.32f)
                primaryPath.lineTo(left + w * 0.36f, top + h * 0.80f)
                primaryPath.lineTo(left + w * 0.16f, top + h * 0.84f)
                primaryPath.lineTo(left + w * 0.20f, top + h * 0.64f)
                primaryPath.close()
                canvas.drawPath(primaryPath, iconStrokePaint)

                // Ledger baseline
                canvas.drawLine(
                    left + w * 0.50f,
                    top + h * 0.84f,
                    left + w * 0.86f,
                    top + h * 0.84f,
                    iconStrokePaint
                )
            }
        }
    }

    private fun drawProgressiveCheckmark(
        canvas: AndroidCanvas,
        cx: Float,
        cy: Float,
        size: Float,
        progress: Float
    ) {
        val left = cx - size / 2f
        val top = cy - size / 2f
        val startX = left + size * 0.18f
        val startY = top + size * 0.52f
        val midX = left + size * 0.43f
        val midY = top + size * 0.76f
        val endX = left + size * 0.84f
        val endY = top + size * 0.26f

        val leg1 = (progress / 0.42f).coerceIn(0f, 1f)
        val leg2 = ((progress - 0.42f) / 0.58f).coerceIn(0f, 1f)

        checkmarkPath.reset()
        checkmarkPath.moveTo(startX, startY)
        if (leg1 > 0f) {
            checkmarkPath.lineTo(
                startX + (midX - startX) * leg1,
                startY + (midY - startY) * leg1
            )
        }
        if (leg2 > 0f) {
            checkmarkPath.lineTo(
                midX + (endX - midX) * leg2,
                midY + (endY - midY) * leg2
            )
        }
        iconStrokePaint.color = AndroidColor.WHITE
        iconStrokePaint.strokeWidth = 2.6f * density
        canvas.drawPath(checkmarkPath, iconStrokePaint)
    }

    private fun showDismissZone() {
        if (dismissZoneView != null) return
        try {
            val zoneSizePx = (108f * density).roundToInt()
            val bottomMarginPx = (34f * density).roundToInt()
            @Suppress("DEPRECATION")
            val windowType = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
            } else {
                WindowManager.LayoutParams.TYPE_PHONE
            }
            val zoneParams = WindowManager.LayoutParams(
                zoneSizePx,
                zoneSizePx,
                windowType,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                    WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or
                    WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
                PixelFormat.TRANSLUCENT
            ).apply {
                gravity = Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL
                y = bottomMarginPx
            }
            val zoneView = QuickCommandDismissZoneView(context)
            zoneView.alpha = 0f
            zoneView.translationY = 34f * density
            windowManager.addView(zoneView, zoneParams)
            dismissZoneView = zoneView
            zoneView.animate()
                .alpha(1f)
                .translationY(0f)
                .setDuration(190L)
                .setInterpolator(DecelerateInterpolator(1.5f))
                .start()
        } catch (_: Throwable) {
            dismissZoneView = null
        }
    }

    internal fun hideDismissZoneImmediately() {
        val zoneView = dismissZoneView ?: return
        dismissZoneView = null
        isOverDismissZone = false
        try {
            zoneView.animate().cancel()
            windowManager.removeViewImmediate(zoneView)
        } catch (_: Throwable) {
            try {
                windowManager.removeView(zoneView)
            } catch (_: Throwable) {
            }
        }
    }

    private fun hideDismissZoneAnimated() {
        val zoneView = dismissZoneView ?: return
        dismissZoneView = null
        isOverDismissZone = false
        try {
            zoneView.animate().cancel()
            zoneView.animate()
                .alpha(0f)
                .translationY(28f * density)
                .setDuration(150L)
                .withEndAction {
                    try {
                        windowManager.removeViewImmediate(zoneView)
                    } catch (_: Throwable) {
                        try {
                            windowManager.removeView(zoneView)
                        } catch (_: Throwable) {
                        }
                    }
                }
                .start()
        } catch (_: Throwable) {
            try {
                windowManager.removeView(zoneView)
            } catch (_: Throwable) {
            }
        }
    }

    private fun isOrbInsideDismissTarget(windowX: Int, windowY: Int): Boolean {
        val dm = resources.displayMetrics
        val orbCenterX = windowX + (width / 2f)
        val orbCenterY = windowY + (height / 2f)
        val targetCenterX = dm.widthPixels / 2f
        val targetCenterY = dm.heightPixels - (88f * density)
        val hitRadiusPx = 76f * density
        return hypot(orbCenterX - targetCenterX, orbCenterY - targetCenterY) <= hitRadiusPx
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        if (event.actionMasked == MotionEvent.ACTION_OUTSIDE) {
            if (phase == OverlayPhase.EXPANDED_INPUT || phase == OverlayPhase.ERROR_FEEDBACK) {
                collapseToFloatingIcon()
                return true
            }
        }

        if (phase != OverlayPhase.COLLAPSED) {
            if (event.actionMasked == MotionEvent.ACTION_UP) {
                val tx = event.x
                val ty = event.y
                val hitPad = 8f * density
                if (hypot(tx - closeBtnBounds.centerX(), ty - closeBtnBounds.centerY()) <= closeBtnBounds.width() / 2f + hitPad) {
                    if (phase != OverlayPhase.SENDING) {
                        collapseToFloatingIcon()
                    }
                    return true
                }
                if (hypot(tx - sendBtnBounds.centerX(), ty - sendBtnBounds.centerY()) <= sendBtnBounds.width() / 2f + hitPad) {
                    if (phase == OverlayPhase.EXPANDED_INPUT) {
                        submitTypedCommand()
                    }
                    return true
                }
            }
            return true
        }

        // Collapsed state: 100% fluid 1:1 raw-coordinate dragging + bottom (X) dismiss target + tap to expand
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                downRawX = event.rawX
                downRawY = event.rawY
                initialWindowX = windowLayoutParams.x
                initialWindowY = windowLayoutParams.y
                isDragging = false
                isOverDismissZone = false
                return true
            }
            MotionEvent.ACTION_MOVE -> {
                val dx = event.rawX - downRawX
                val dy = event.rawY - downRawY
                if (!isDragging && hypot(dx, dy) > touchSlop) {
                    isDragging = true
                    showDismissZone()
                }
                if (isDragging) {
                    val dm = resources.displayMetrics
                    val maxX = (dm.widthPixels - width).coerceAtLeast(0)
                    val maxY = (dm.heightPixels - height).coerceAtLeast(0)
                    val newX = (initialWindowX + dx.roundToInt()).coerceIn(0, maxX)
                    val newY = (initialWindowY + dy.roundToInt()).coerceIn(0, maxY)
                    windowLayoutParams.x = newX
                    windowLayoutParams.y = newY
                    savedCollapsedX = newX
                    savedCollapsedY = newY
                    QuickCommandNotificationManager.systemWindowX = newX
                    QuickCommandNotificationManager.systemWindowY = newY
                    try {
                        windowManager.updateViewLayout(this, windowLayoutParams)
                    } catch (_: Throwable) {
                    }

                    val hoveringDismiss = isOrbInsideDismissTarget(newX, newY)
                    if (hoveringDismiss != isOverDismissZone) {
                        isOverDismissZone = hoveringDismiss
                        dismissZoneView?.setDismissHoverActive(hoveringDismiss)
                        if (hoveringDismiss) {
                            performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
                        }
                        animate()
                            .scaleX(if (hoveringDismiss) 0.84f else 1f)
                            .scaleY(if (hoveringDismiss) 0.84f else 1f)
                            .alpha(if (hoveringDismiss) 0.78f else 1f)
                            .setDuration(120L)
                            .start()
                    }
                }
                return true
            }
            MotionEvent.ACTION_UP -> {
                if (!isDragging) {
                    expandToInputBar()
                } else {
                    val shouldDismiss = isOverDismissZone || isOrbInsideDismissTarget(windowLayoutParams.x, windowLayoutParams.y)
                    scaleX = 1f
                    scaleY = 1f
                    alpha = 1f
                    if (shouldDismiss) {
                        hideDismissZoneImmediately()
                        // Preserve the previous comfortable screen position so the icon returns there on next screen-on
                        savedCollapsedX = initialWindowX
                        savedCollapsedY = initialWindowY
                        QuickCommandNotificationManager.saveSystemWindowPosition(
                            context = context,
                            x = initialWindowX,
                            y = initialWindowY
                        )
                        QuickCommandNotificationManager.dismissTemporarilyUntilScreenOn(context)
                    } else {
                        hideDismissZoneAnimated()
                        QuickCommandNotificationManager.saveSystemWindowPosition(
                            context = context,
                            x = windowLayoutParams.x,
                            y = windowLayoutParams.y
                        )
                    }
                }
                isDragging = false
                isOverDismissZone = false
                return true
            }
            MotionEvent.ACTION_CANCEL -> {
                scaleX = 1f
                scaleY = 1f
                alpha = 1f
                hideDismissZoneAnimated()
                if (isDragging) {
                    QuickCommandNotificationManager.saveSystemWindowPosition(
                        context = context,
                        x = windowLayoutParams.x,
                        y = windowLayoutParams.y
                    )
                }
                isDragging = false
                isOverDismissZone = false
                return true
            }
        }
        return super.onTouchEvent(event)
    }
}

/**
 * Bottom-center circular "(X)" dismiss target shown while the user drags the floating
 * quick-command orb. Dropping the orb inside hides it temporarily until the next screen turn-on.
 */
private class QuickCommandDismissZoneView(context: Context) : View(context) {
    private val density = resources.displayMetrics.density
    private var hoverFraction = 0f
    private var hoverAnimator: ValueAnimator? = null

    private val circleFillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
    }
    private val circleBorderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 2.2f * density
    }
    private val glowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
    }
    private val crossPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
        strokeWidth = 2.6f * density
        color = AndroidColor.WHITE
    }

    fun setDismissHoverActive(hovered: Boolean) {
        val target = if (hovered) 1f else 0f
        hoverAnimator?.cancel()
        hoverAnimator = ValueAnimator.ofFloat(hoverFraction, target).apply {
            duration = 150L
            interpolator = DecelerateInterpolator()
            addUpdateListener { anim ->
                hoverFraction = (anim.animatedValue as Float).coerceIn(0f, 1f)
                invalidate()
            }
            start()
        }
    }

    override fun onDraw(canvas: AndroidCanvas) {
        super.onDraw(canvas)
        val cx = width / 2f
        val cy = height / 2f
        val baseRadius = 27f * density
        val radius = baseRadius + (6.5f * density * hoverFraction)

        // Subtle outer halo when hovered
        if (hoverFraction > 0.02f) {
            glowPaint.shader = RadialGradient(
                cx, cy, radius + 16f * density,
                AndroidColor.argb((125 * hoverFraction).roundToInt().coerceIn(0, 255), 239, 68, 68),
                AndroidColor.TRANSPARENT,
                Shader.TileMode.CLAMP
            )
            canvas.drawCircle(cx, cy, radius + 16f * density, glowPaint)
        }

        // Interpolate dark translucent slate -> vivid crimson red on hover
        val r = (30 + (220 - 30) * hoverFraction).roundToInt().coerceIn(0, 255)
        val g = (41 + (38 - 41) * hoverFraction).roundToInt().coerceIn(0, 255)
        val b = (59 + (38 - 59) * hoverFraction).roundToInt().coerceIn(0, 255)
        val a = (212 + (245 - 212) * hoverFraction).roundToInt().coerceIn(0, 255)
        circleFillPaint.color = AndroidColor.argb(a, r, g, b)
        canvas.drawCircle(cx, cy, radius, circleFillPaint)

        circleBorderPaint.color = if (hoverFraction > 0.35f) {
            AndroidColor.parseColor("#FCA5A5")
        } else {
            AndroidColor.argb(175, 226, 232, 240)
        }
        canvas.drawCircle(cx, cy, radius, circleBorderPaint)

        // Crisp centered (X) icon
        val half = (8.5f + 2.2f * hoverFraction) * density
        crossPaint.strokeWidth = (2.4f + 0.5f * hoverFraction) * density
        canvas.drawLine(cx - half, cy - half, cx + half, cy + half, crossPaint)
        canvas.drawLine(cx + half, cy - half, cx - half, cy + half, crossPaint)
    }
}

/**
 * Lifecycle synchronizer for the system-wide floating command icon.
 *
 * When the application is open in the foreground, the floating icon is NOT shown
 * (it detaches automatically on resume and re-attaches over other applications when the user
 * leaves/minimizes the app).
 */
@Composable
fun QuickCommandFloatingPlaneOverlay(
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val isEnabled by QuickCommandNotificationManager.enabledFlow.collectAsState()

    LaunchedEffect(context, isEnabled) {
        QuickCommandNotificationManager.isEnabled(context)
        QuickCommandNotificationManager.syncSystemOverlayService(context)
    }

    DisposableEffect(lifecycleOwner, context) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> {
                    QuickCommandNotificationManager.refreshOverlayPermissionState(context)
                    QuickCommandNotificationManager.setAppForegroundState(context, true)
                }
                Lifecycle.Event.ON_PAUSE -> {
                    QuickCommandNotificationManager.setAppForegroundState(context, false)
                }
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }
}

/**
 * Compose preview badge rendering any of the 6 [QuickCommandFloatingIconStyle] designs
 * for the visual Icon Selector in Settings and Assistant screens.
 */
@Composable
fun FloatingCommandIconStylePreviewOrb(
    style: QuickCommandFloatingIconStyle,
    modifier: Modifier = Modifier
) {
    val topColor = Color(AndroidColor.parseColor(style.topColorHex))
    val bottomColor = Color(AndroidColor.parseColor(style.bottomColorHex))
    val ringColor = Color(AndroidColor.parseColor(style.ringColorHex))

    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val r = size.minDimension / 2f

        // 1. Orb Gradient Fill
        drawCircle(
            brush = Brush.linearGradient(
                colors = listOf(topColor, bottomColor),
                start = Offset(0f, 0f),
                end = Offset(w, h)
            ),
            radius = r
        )

        // 2. Top-left glossy highlight
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(Color.White.copy(alpha = 0.28f), Color.Transparent),
                center = Offset(w * 0.30f, h * 0.26f),
                radius = r * 1.1f
            ),
            radius = r
        )

        // 3. Outer & Inner precision bezel rings
        drawCircle(
            color = ringColor,
            radius = r - 1.dp.toPx(),
            style = Stroke(width = 1.6.dp.toPx())
        )
        drawCircle(
            color = Color.White.copy(alpha = 0.22f),
            radius = r - 4.2.dp.toPx(),
            style = Stroke(width = 1.dp.toPx())
        )

        // 4. Vector Emblem in center
        val iconSize = size.minDimension * 0.48f
        val left = (w - iconSize) / 2f
        val top = (h - iconSize) / 2f
        val cx = w / 2f
        val cy = h / 2f

        when (style) {
            QuickCommandFloatingIconStyle.BOLT_COMMAND -> {
                val boltPath = Path().apply {
                    moveTo(left + iconSize * 0.56f, top + iconSize * 0.06f)
                    lineTo(left + iconSize * 0.18f, top + iconSize * 0.54f)
                    lineTo(left + iconSize * 0.47f, top + iconSize * 0.54f)
                    lineTo(left + iconSize * 0.36f, top + iconSize * 0.94f)
                    lineTo(left + iconSize * 0.82f, top + iconSize * 0.42f)
                    lineTo(left + iconSize * 0.52f, top + iconSize * 0.42f)
                    close()
                }
                drawPath(path = boltPath, color = Color.White)

                val spX = left + iconSize * 0.80f
                val spY = top + iconSize * 0.20f
                val spR = iconSize * 0.09f
                drawLine(
                    color = Color.White,
                    start = Offset(spX - spR, spY),
                    end = Offset(spX + spR, spY),
                    strokeWidth = 1.6.dp.toPx(),
                    cap = StrokeCap.Round
                )
                drawLine(
                    color = Color.White,
                    start = Offset(spX, spY - spR),
                    end = Offset(spX, spY + spR),
                    strokeWidth = 1.6.dp.toPx(),
                    cap = StrokeCap.Round
                )
            }

            QuickCommandFloatingIconStyle.EMERALD_COIN -> {
                drawCircle(
                    color = Color.White,
                    radius = iconSize * 0.42f,
                    center = Offset(cx, cy),
                    style = Stroke(width = 1.8.dp.toPx())
                )
                drawLine(
                    color = Color.White,
                    start = Offset(cx, top + iconSize * 0.20f),
                    end = Offset(cx, top + iconSize * 0.80f),
                    strokeWidth = 1.9.dp.toPx(),
                    cap = StrokeCap.Round
                )
                val sPath = Path().apply {
                    moveTo(left + iconSize * 0.64f, top + iconSize * 0.33f)
                    cubicTo(
                        left + iconSize * 0.34f, top + iconSize * 0.22f,
                        left + iconSize * 0.30f, top + iconSize * 0.48f,
                        cx, cy
                    )
                    cubicTo(
                        left + iconSize * 0.70f, top + iconSize * 0.52f,
                        left + iconSize * 0.66f, top + iconSize * 0.78f,
                        left + iconSize * 0.36f, top + iconSize * 0.67f
                    )
                }
                drawPath(
                    path = sPath,
                    color = Color.White,
                    style = Stroke(width = 1.9.dp.toPx(), cap = StrokeCap.Round)
                )
            }

            QuickCommandFloatingIconStyle.SMART_TERMINAL -> {
                val chevron = Path().apply {
                    moveTo(left + iconSize * 0.18f, top + iconSize * 0.28f)
                    lineTo(left + iconSize * 0.46f, cy)
                    lineTo(left + iconSize * 0.18f, top + iconSize * 0.72f)
                }
                drawPath(
                    path = chevron,
                    color = Color.White,
                    style = Stroke(width = 2.2.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
                )
                drawLine(
                    color = ringColor,
                    start = Offset(left + iconSize * 0.52f, top + iconSize * 0.72f),
                    end = Offset(left + iconSize * 0.84f, top + iconSize * 0.72f),
                    strokeWidth = 2.2.dp.toPx(),
                    cap = StrokeCap.Round
                )
            }

            QuickCommandFloatingIconStyle.GOLD_VAULT -> {
                drawRoundRect(
                    color = Color.White,
                    topLeft = Offset(left + iconSize * 0.14f, top + iconSize * 0.24f),
                    size = Size(iconSize * 0.72f, iconSize * 0.54f),
                    cornerRadius = CornerRadius(4.dp.toPx(), 4.dp.toPx()),
                    style = Stroke(width = 1.9.dp.toPx())
                )
                drawRoundRect(
                    color = Color.White,
                    topLeft = Offset(left + iconSize * 0.58f, top + iconSize * 0.41f),
                    size = Size(iconSize * 0.30f, iconSize * 0.20f),
                    cornerRadius = CornerRadius(3.dp.toPx(), 3.dp.toPx())
                )
            }

            QuickCommandFloatingIconStyle.DELTA_PULSE -> {
                val nose = Offset(left + iconSize * 0.88f, top + iconSize * 0.16f)
                val leftWing = Offset(left + iconSize * 0.10f, top + iconSize * 0.46f)
                val centerNotch = Offset(left + iconSize * 0.40f, top + iconSize * 0.58f)
                val bottomWing = Offset(left + iconSize * 0.68f, top + iconSize * 0.88f)

                val upperWing = Path().apply {
                    moveTo(nose.x, nose.y)
                    lineTo(leftWing.x, leftWing.y)
                    lineTo(centerNotch.x, centerNotch.y)
                    close()
                }
                drawPath(path = upperWing, color = Color.White)

                val lowerWing = Path().apply {
                    moveTo(nose.x, nose.y)
                    lineTo(centerNotch.x, centerNotch.y)
                    lineTo(bottomWing.x, bottomWing.y)
                    close()
                }
                drawPath(path = lowerWing, color = ringColor)
            }

            QuickCommandFloatingIconStyle.CRIMSON_PEN -> {
                val penPath = Path().apply {
                    moveTo(left + iconSize * 0.68f, top + iconSize * 0.16f)
                    lineTo(left + iconSize * 0.84f, top + iconSize * 0.32f)
                    lineTo(left + iconSize * 0.36f, top + iconSize * 0.80f)
                    lineTo(left + iconSize * 0.16f, top + iconSize * 0.84f)
                    lineTo(left + iconSize * 0.20f, top + iconSize * 0.64f)
                    close()
                }
                drawPath(
                    path = penPath,
                    color = Color.White,
                    style = Stroke(width = 1.9.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
                )
                drawLine(
                    color = Color.White,
                    start = Offset(left + iconSize * 0.50f, top + iconSize * 0.84f),
                    end = Offset(left + iconSize * 0.86f, top + iconSize * 0.84f),
                    strokeWidth = 1.9.dp.toPx(),
                    cap = StrokeCap.Round
                )
            }
        }
    }
}
