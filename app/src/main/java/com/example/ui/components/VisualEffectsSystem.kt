package com.example.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathMeasure
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * Global flag controlling the translucent specular "Liquid Glass" button aesthetic
 * across the entire application.
 */
val LocalLiquidGlassButtonsEnabled = compositionLocalOf { false }

/**
 * Global flag controlling the centered checkmark explosion animation when completing
 * a long-press confirmation action.
 */
val LocalLongPressSuccessBurstEnabled = compositionLocalOf { true }

@Immutable
data class SuccessBurstEvent(
    val id: Long,
    val accentColor: Color,
    val label: String
)

/**
 * Global event dispatcher for the centered checkmark explosion overlay.
 * Respects the user preference in Configuración.
 */
object LongPressSuccessBurstController {
    private val _eventFlow = MutableStateFlow<SuccessBurstEvent?>(null)
    val eventFlow: StateFlow<SuccessBurstEvent?> = _eventFlow.asStateFlow()

    @Volatile
    private var seq = 0L

    fun trigger(
        accentColor: Color = Color(0xFF10B981),
        label: String = "¡Registrado!"
    ) {
        if (!AppOperationalPreferences.currentLongPressBurstEnabled()) return
        seq += 1L
        _eventFlow.value = SuccessBurstEvent(
            id = seq,
            accentColor = accentColor,
            label = label
        )
    }

    fun clear(eventId: Long) {
        if (_eventFlow.value?.id == eventId) {
            _eventFlow.value = null
        }
    }
}

/**
 * Applies a multi-layered Liquid Glass finish (frosted vertical sheen, specular top pill
 * highlight, luminous diagonal refraction rim, and soft ambient elevation) onto any button
 * or interactive action container. No-op when Liquid Glass is disabled globally.
 */
@Composable
fun Modifier.liquidGlassIfEnabled(
    shape: Shape,
    tintColor: Color = MaterialTheme.colorScheme.primary,
    forceEnable: Boolean = false,
    elevation: Dp = 6.dp
): Modifier {
    val enabled = forceEnable || LocalLiquidGlassButtonsEnabled.current
    if (!enabled) return this
    return this
        .shadow(
            elevation = elevation,
            shape = shape,
            ambientColor = tintColor.copy(alpha = 0.28f),
            spotColor = tintColor.copy(alpha = 0.34f)
        )
        .clip(shape)
        .background(
            brush = Brush.verticalGradient(
                colors = listOf(
                    Color.White.copy(alpha = 0.24f),
                    tintColor.copy(alpha = 0.12f),
                    Color.White.copy(alpha = 0.08f)
                )
            ),
            shape = shape
        )
        .border(
            width = 1.2.dp,
            brush = Brush.linearGradient(
                colors = listOf(
                    Color.White.copy(alpha = 0.72f),
                    tintColor.copy(alpha = 0.24f),
                    Color.White.copy(alpha = 0.44f)
                )
            ),
            shape = shape
        )
        .drawWithContent {
            drawContent()
            val w = size.width
            val h = size.height
            if (w > 12f && h > 12f) {
                // Top curved specular gloss bar
                val insetX = w * 0.10f
                val glossH = (h * 0.40f).coerceAtLeast(4f)
                drawRoundRect(
                    brush = Brush.verticalGradient(
                        colors = listOf(
                            Color.White.copy(alpha = 0.34f),
                            Color.White.copy(alpha = 0.03f)
                        ),
                        startY = 0f,
                        endY = glossH
                    ),
                    topLeft = Offset(insetX, 1.5f),
                    size = Size((w - insetX * 2f).coerceAtLeast(1f), glossH),
                    cornerRadius = CornerRadius(glossH * 0.5f, glossH * 0.5f)
                )
                // Crisp subtle lower refraction edge
                drawLine(
                    brush = Brush.horizontalGradient(
                        colors = listOf(
                            Color.Transparent,
                            Color.White.copy(alpha = 0.40f),
                            Color.Transparent
                        )
                    ),
                    start = Offset(w * 0.14f, h - 1.5f),
                    end = Offset(w * 0.86f, h - 1.5f),
                    strokeWidth = 1.4f
                )
            }
        }
}

private data class BurstParticleSpec(
    val angleRad: Float,
    val distanceDp: Float,
    val sizeDp: Float,
    val isDiamond: Boolean,
    val isPill: Boolean,
    val colorIndex: Int,
    val spinDeg: Float
)

/**
 * Full-screen non-blocking overlay mounted once at the root of the app shell.
 * Displays an animated shockwave, radial particle explosion, glassmorphic emerald circle,
 * and live stroke-drawn checkmark right in the center of the screen.
 */
@Composable
fun GlobalSuccessBurstOverlay(
    modifier: Modifier = Modifier
) {
    val event by LongPressSuccessBurstController.eventFlow.collectAsState()
    val burstEnabled = LocalLongPressSuccessBurstEnabled.current
    val activeEvent = if (burstEnabled) event else null

    if (activeEvent == null) return

    val badgeScale = remember(activeEvent.id) { Animatable(0.25f) }
    val checkProgress = remember(activeEvent.id) { Animatable(0f) }
    val explosionProgress = remember(activeEvent.id) { Animatable(0f) }
    val overallAlpha = remember(activeEvent.id) { Animatable(1f) }

    val particles = remember(activeEvent.id) {
        val count = 16
        List(count) { idx ->
            val baseAngle = (idx * (360f / count)) * (PI / 180.0).toFloat()
            val jitter = if (idx % 2 == 0) 0.08f else -0.07f
            val distance = when (idx % 3) {
                0 -> 108f
                1 -> 86f
                else -> 124f
            }
            val size = when (idx % 3) {
                0 -> 9f
                1 -> 6.5f
                else -> 11f
            }
            BurstParticleSpec(
                angleRad = baseAngle + jitter,
                distanceDp = distance,
                sizeDp = size,
                isDiamond = idx % 4 == 0,
                isPill = idx % 3 == 2,
                colorIndex = idx % 4,
                spinDeg = if (idx % 2 == 0) 140f else -110f
            )
        }
    }

    LaunchedEffect(activeEvent.id) {
        badgeScale.snapTo(0.25f)
        checkProgress.snapTo(0f)
        explosionProgress.snapTo(0f)
        overallAlpha.snapTo(1f)

        launch {
            badgeScale.animateTo(
                targetValue = 1f,
                animationSpec = spring(
                    dampingRatio = Spring.DampingRatioMediumBouncy,
                    stiffness = Spring.StiffnessMediumLow
                )
            )
        }
        launch {
            delay(75L)
            checkProgress.animateTo(
                targetValue = 1f,
                animationSpec = tween(
                    durationMillis = 320,
                    easing = CubicBezierEasing(0.22f, 1f, 0.36f, 1f)
                )
            )
        }
        launch {
            explosionProgress.animateTo(
                targetValue = 1f,
                animationSpec = tween(
                    durationMillis = 720,
                    easing = CubicBezierEasing(0.16f, 0.84f, 0.32f, 1f)
                )
            )
        }
        delay(680L)
        overallAlpha.animateTo(
            targetValue = 0f,
            animationSpec = tween(durationMillis = 260, easing = FastOutSlowInEasing)
        )
        LongPressSuccessBurstController.clear(activeEvent.id)
    }

    val accent = activeEvent.accentColor
    val palette = remember(accent) {
        listOf(
            accent,
            Color(0xFF6EE7B7),
            Color(0xFFFBBF24),
            Color(0xFFE2E8F0)
        )
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .graphicsLayer { alpha = overallAlpha.value },
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.size(280.dp)) {
            val center = Offset(size.width / 2f, size.height / 2f)
            val exp = explosionProgress.value.coerceIn(0f, 1f)
            val fadeOut = (1f - exp).coerceIn(0f, 1f)

            // Outer shockwave ring
            val outerRadius = (36.dp.toPx() + exp * 92.dp.toPx())
            drawCircle(
                color = accent.copy(alpha = 0.45f * fadeOut),
                radius = outerRadius,
                center = center,
                style = Stroke(width = (3.5.dp.toPx() * fadeOut).coerceAtLeast(0.5f))
            )

            // Secondary crisp silver ring
            val innerRingRadius = (28.dp.toPx() + exp * 68.dp.toPx())
            drawCircle(
                color = Color.White.copy(alpha = 0.50f * fadeOut),
                radius = innerRingRadius,
                center = center,
                style = Stroke(width = (2.dp.toPx() * fadeOut).coerceAtLeast(0.5f))
            )

            // Radial burst particles
            particles.forEach { spec ->
                val distPx = spec.distanceDp.dp.toPx() * exp
                val gravityDrop = 14.dp.toPx() * exp * exp
                val px = center.x + cos(spec.angleRad) * distPx
                val py = center.y + sin(spec.angleRad) * distPx + gravityDrop
                val pColor = palette[spec.colorIndex].copy(
                    alpha = (1f - exp * exp).coerceIn(0f, 1f)
                )
                val pSize = spec.sizeDp.dp.toPx() * (1f - exp * 0.35f)
                val angleDeg = (spec.angleRad * 180f / PI.toFloat()) + spec.spinDeg * exp

                when {
                    spec.isDiamond -> {
                        rotate(degrees = angleDeg, pivot = Offset(px, py)) {
                            val half = pSize * 0.65f
                            val diamond = Path().apply {
                                moveTo(px, py - half)
                                lineTo(px + half * 0.68f, py)
                                lineTo(px, py + half)
                                lineTo(px - half * 0.68f, py)
                                close()
                            }
                            drawPath(path = diamond, color = pColor)
                        }
                    }

                    spec.isPill -> {
                        rotate(degrees = angleDeg, pivot = Offset(px, py)) {
                            drawRoundRect(
                                color = pColor,
                                topLeft = Offset(px - pSize * 0.9f, py - pSize * 0.3f),
                                size = Size(pSize * 1.8f, pSize * 0.6f),
                                cornerRadius = CornerRadius(pSize * 0.3f, pSize * 0.3f)
                            )
                        }
                    }

                    else -> {
                        drawCircle(
                            color = pColor,
                            radius = pSize * 0.5f,
                            center = Offset(px, py)
                        )
                    }
                }
            }
        }

        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.graphicsLayer {
                scaleX = badgeScale.value
                scaleY = badgeScale.value
            }
        ) {
            Box(
                modifier = Modifier
                    .size(92.dp)
                    .shadow(
                        elevation = 16.dp,
                        shape = RoundedCornerShape(46.dp),
                        ambientColor = accent.copy(alpha = 0.55f),
                        spotColor = accent.copy(alpha = 0.65f)
                    )
                    .clip(RoundedCornerShape(46.dp))
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(
                                accent.copy(alpha = 0.98f),
                                Color(0xFF047857)
                            )
                        )
                    )
                    .border(
                        width = 2.dp,
                        brush = Brush.linearGradient(
                            colors = listOf(
                                Color.White.copy(alpha = 0.85f),
                                accent.copy(alpha = 0.3f),
                                Color.White.copy(alpha = 0.55f)
                            )
                        ),
                        shape = RoundedCornerShape(46.dp)
                    ),
                contentAlignment = Alignment.Center
            ) {
                Canvas(modifier = Modifier.size(46.dp)) {
                    val fullCheck = Path().apply {
                        moveTo(size.width * 0.16f, size.height * 0.52f)
                        lineTo(size.width * 0.40f, size.height * 0.76f)
                        lineTo(size.width * 0.84f, size.height * 0.26f)
                    }
                    val measure = PathMeasure()
                    measure.setPath(fullCheck, false)
                    val drawn = Path()
                    measure.getSegment(
                        startDistance = 0f,
                        stopDistance = measure.length * checkProgress.value.coerceIn(0f, 1f),
                        destination = drawn,
                        startWithMoveTo = true
                    )
                    drawPath(
                        path = drawn,
                        color = Color.White,
                        style = Stroke(
                            width = 5.5.dp.toPx(),
                            cap = StrokeCap.Round,
                            join = StrokeJoin.Round
                        )
                    )
                }
            }

            if (activeEvent.label.isNotBlank()) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = Color(0xFF0F172A).copy(alpha = 0.88f),
                    border = androidx.compose.foundation.BorderStroke(
                        width = 1.dp,
                        color = Color.White.copy(alpha = 0.22f)
                    ),
                    shadowElevation = 6.dp
                ) {
                    Text(
                        text = activeEvent.label,
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.ExtraBold,
                        color = Color.White,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 7.dp)
                    )
                }
            }
        }
    }
}
