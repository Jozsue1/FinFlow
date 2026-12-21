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
import androidx.compose.material3.ButtonColors
import androidx.compose.material3.ButtonDefaults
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
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathMeasure
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.ui.theme.isDarkThemeActive
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * Global flag controlling the optical "Liquid Glass" button aesthetic
 * across the entire application.
 */
val LocalLiquidGlassButtonsEnabled = compositionLocalOf { false }

/**
 * Global flag controlling the centered checkmark explosion animation when completing
 * a long-press confirmation action.
 */
val LocalLongPressSuccessBurstEnabled = compositionLocalOf { true }

enum class LiquidGlassVariant {
    /** Deep colored optical glass with volumetric depth, Fresnel edge, and bottom caustic bounce. */
    PRIMARY,
    /** Ultra-clean frosted crystalline glass for secondary, outlined, and icon controls. */
    FROSTED,
    /** Compact luminous capsule glass for floating bars, badges, and navigation pills. */
    TINTED_PILL
}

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
 * Returns translucent optical container colors when Liquid Glass is active globally,
 * or standard Material 3 colors when disabled.
 */
@Composable
fun liquidGlassButtonColors(
    containerColor: Color = MaterialTheme.colorScheme.primary,
    contentColor: Color = MaterialTheme.colorScheme.onPrimary,
    disabledContainerColor: Color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.12f),
    disabledContentColor: Color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.38f),
    forceEnable: Boolean = false
): ButtonColors {
    val enabled = forceEnable || LocalLiquidGlassButtonsEnabled.current
    if (!enabled) {
        return ButtonDefaults.buttonColors(
            containerColor = containerColor,
            contentColor = contentColor,
            disabledContainerColor = disabledContainerColor,
            disabledContentColor = disabledContentColor
        )
    }
    val isDark = isDarkThemeActive
    val glassAlpha = if (isDark) 0.72f else 0.80f
    return ButtonDefaults.buttonColors(
        containerColor = containerColor.copy(alpha = glassAlpha),
        contentColor = contentColor,
        disabledContainerColor = disabledContainerColor,
        disabledContentColor = disabledContentColor
    )
}

/**
 * Returns frosted crystalline colors for outlined / secondary buttons when Liquid Glass is enabled.
 */
@Composable
fun liquidGlassOutlinedButtonColors(
    contentColor: Color = MaterialTheme.colorScheme.primary,
    tintColor: Color = contentColor,
    forceEnable: Boolean = false
): ButtonColors {
    val enabled = forceEnable || LocalLiquidGlassButtonsEnabled.current
    if (!enabled) {
        return ButtonDefaults.outlinedButtonColors(contentColor = contentColor)
    }
    val isDark = isDarkThemeActive
    return ButtonDefaults.outlinedButtonColors(
        containerColor = if (isDark) {
            tintColor.copy(alpha = 0.14f)
        } else {
            Color.White.copy(alpha = 0.62f)
        },
        contentColor = contentColor
    )
}

/**
 * Resolves an exact [Path] for any Compose [Shape] so optical glass overlays, caustics,
 * and Fresnel specular edges align with sub-pixel accuracy on circles, pills, and rounded rects.
 */
private fun Outline.toClipPath(): Path {
    return when (this) {
        is Outline.Rectangle -> Path().apply { addRect(rect) }
        is Outline.Rounded -> Path().apply { addRoundRect(roundRect) }
        is Outline.Generic -> path
    }
}

/**
 * Flagship multi-layer optical Liquid Glass modifier inspired by modern spatial glass surfaces.
 *
 * Optical stack (when enabled):
 * 1. Soft colored ambient shadow + optical separation depth.
 * 2. Exact-shape clipped volumetric lens dome (upper-left soft radial luminance).
 * 3. Subtle diagonal refractive sheen + internal bottom caustic bounce light.
 * 4. Dual-rim Fresnel contour: outer chromatic specular highlight + inner micro-bevel hairline.
 *
 * Completely zero-cost no-op when Liquid Glass is disabled in Configuración.
 */
@Composable
fun Modifier.liquidGlassIfEnabled(
    shape: Shape,
    tintColor: Color = MaterialTheme.colorScheme.primary,
    variant: LiquidGlassVariant = LiquidGlassVariant.PRIMARY,
    forceEnable: Boolean = false,
    elevation: Dp = 8.dp
): Modifier {
    val enabled = forceEnable || LocalLiquidGlassButtonsEnabled.current
    if (!enabled) return this
    val isDark = isDarkThemeActive
    val tintIsVeryBright = tintColor.luminance() > 0.72f

    // Subtle cool prismatic specular highlight blended with pure white for crisp glass dispersion
    val specularTop = if (isDark) {
        Color(0xFFF8FAFC).copy(alpha = if (variant == LiquidGlassVariant.FROSTED) 0.52f else 0.78f)
    } else {
        Color.White.copy(alpha = if (variant == LiquidGlassVariant.FROSTED) 0.92f else 0.88f)
    }
    val specularSide = if (isDark) {
        Color(0xFFBAE6FD).copy(alpha = 0.16f)
    } else {
        tintColor.copy(alpha = 0.22f)
    }
    val specularBottom = if (isDark) {
        Color.White.copy(alpha = 0.30f)
    } else {
        Color.White.copy(alpha = 0.68f)
    }

    val ambientAlpha = when (variant) {
        LiquidGlassVariant.PRIMARY -> if (isDark) 0.42f else 0.30f
        LiquidGlassVariant.FROSTED -> if (isDark) 0.22f else 0.16f
        LiquidGlassVariant.TINTED_PILL -> if (isDark) 0.30f else 0.22f
    }

    return this
        .shadow(
            elevation = elevation,
            shape = shape,
            ambientColor = tintColor.copy(alpha = ambientAlpha),
            spotColor = tintColor.copy(alpha = (ambientAlpha + 0.10f).coerceAtMost(0.55f))
        )
        .clip(shape)
        .drawWithContent {
            val w = size.width
            val h = size.height
            val outline = shape.createOutline(size, layoutDirection, this)
            val clipShapePath = outline.toClipPath()

            // Base frosted optical veil behind content (enhances translucency on bordered/outlined controls)
            if (w > 4f && h > 4f) {
                clipPath(clipShapePath) {
                    val backdropColors = when (variant) {
                        LiquidGlassVariant.PRIMARY -> listOf(
                            tintColor.copy(alpha = if (isDark) 0.24f else 0.16f),
                            tintColor.copy(alpha = if (isDark) 0.10f else 0.06f),
                            Color.Black.copy(alpha = if (isDark) 0.18f else 0.06f)
                        )
                        LiquidGlassVariant.FROSTED -> listOf(
                            Color.White.copy(alpha = if (isDark) 0.14f else 0.72f),
                            tintColor.copy(alpha = if (isDark) 0.10f else 0.08f),
                            Color.White.copy(alpha = if (isDark) 0.05f else 0.48f)
                        )
                        LiquidGlassVariant.TINTED_PILL -> listOf(
                            Color.White.copy(alpha = if (isDark) 0.16f else 0.42f),
                            tintColor.copy(alpha = if (isDark) 0.20f else 0.14f),
                            Color.White.copy(alpha = if (isDark) 0.06f else 0.18f)
                        )
                    }
                    drawRect(brush = Brush.verticalGradient(backdropColors))
                }
            }

            // Render actual button/surface content
            drawContent()

            if (w > 8f && h > 8f) {
                clipPath(clipShapePath) {
                    // 1. Curved upper-left optical dome luminance (natural curved lens light falloff)
                    val domeAlpha = when {
                        variant == LiquidGlassVariant.FROSTED -> if (isDark) 0.16f else 0.42f
                        tintIsVeryBright -> 0.22f
                        else -> if (isDark) 0.24f else 0.26f
                    }
                    drawRect(
                        brush = Brush.radialGradient(
                            colors = listOf(
                                Color.White.copy(alpha = domeAlpha),
                                Color.White.copy(alpha = domeAlpha * 0.28f),
                                Color.Transparent
                            ),
                            center = Offset(w * 0.26f, -h * 0.18f),
                            radius = maxOf(w, h) * 0.88f
                        )
                    )

                    // 2. Subtle angled refractive light band across glass body (ultra-clean, never plasticky)
                    drawRect(
                        brush = Brush.linearGradient(
                            colors = listOf(
                                Color.White.copy(alpha = if (isDark) 0.10f else 0.14f),
                                Color.Transparent,
                                Color.Transparent,
                                tintColor.copy(alpha = if (isDark) 0.08f else 0.04f),
                                Color.White.copy(alpha = if (isDark) 0.08f else 0.12f)
                            ),
                            start = Offset(0f, 0f),
                            end = Offset(w, h)
                        )
                    )

                    // 3. Signature Liquid Glass bottom caustic bounce light (refracted light pooling at lower edge)
                    val causticColor = if (variant == LiquidGlassVariant.FROSTED) {
                        if (isDark) Color(0xFFBAE6FD) else tintColor
                    } else {
                        Color.White
                    }
                    val causticAlpha = when (variant) {
                        LiquidGlassVariant.PRIMARY -> if (isDark) 0.24f else 0.22f
                        LiquidGlassVariant.FROSTED -> if (isDark) 0.18f else 0.14f
                        LiquidGlassVariant.TINTED_PILL -> if (isDark) 0.22f else 0.20f
                    }
                    drawRect(
                        brush = Brush.radialGradient(
                            colors = listOf(
                                causticColor.copy(alpha = causticAlpha),
                                Color.Transparent
                            ),
                            center = Offset(w * 0.52f, h * 1.12f),
                            radius = (w * 0.55f).coerceAtLeast(h * 0.72f)
                        )
                    )

                    // 4. Inner micro-depth bevel at top & bottom edges
                    val edgeGlowH = (h * 0.22f).coerceIn(3.dp.toPx(), 10.dp.toPx())
                    drawRect(
                        brush = Brush.verticalGradient(
                            colors = listOf(
                                Color.White.copy(alpha = if (isDark) 0.22f else 0.30f),
                                Color.Transparent
                            ),
                            startY = 0f,
                            endY = edgeGlowH
                        ),
                        topLeft = Offset.Zero,
                        size = Size(w, edgeGlowH)
                    )
                    val innerShadowH = (h * 0.16f).coerceIn(2.dp.toPx(), 7.dp.toPx())
                    drawRect(
                        brush = Brush.verticalGradient(
                            colors = listOf(
                                Color.Transparent,
                                Color.Black.copy(alpha = if (isDark) 0.22f else 0.09f)
                            ),
                            startY = h - innerShadowH,
                            endY = h
                        ),
                        topLeft = Offset(0f, h - innerShadowH),
                        size = Size(w, innerShadowH)
                    )

                    // 5. Crisp Fresnel outer glass rim following exact shape geometry (prismatic edge dispersion)
                    val rimWidthPx = 1.4.dp.toPx()
                    drawOutline(
                        outline = outline,
                        brush = Brush.linearGradient(
                            colors = listOf(
                                specularTop,
                                specularSide,
                                tintColor.copy(alpha = if (isDark) 0.22f else 0.16f),
                                specularBottom
                            ),
                            start = Offset(0f, 0f),
                            end = Offset(w, h)
                        ),
                        style = Stroke(width = rimWidthPx)
                    )

                    // 6. Corner-aware top specular catchlight & lower caustic rim hairlines
                    val minSide = minOf(w, h)
                    val catchlightInset = (minSide * 0.34f).coerceIn(8.dp.toPx(), (w * 0.28f).coerceAtLeast(8.dp.toPx()))
                    if (w - catchlightInset * 2f > 8.dp.toPx()) {
                        drawLine(
                            brush = Brush.horizontalGradient(
                                colors = listOf(
                                    Color.Transparent,
                                    Color.White.copy(alpha = if (isDark) 0.65f else 0.88f),
                                    Color.White.copy(alpha = if (isDark) 0.85f else 0.98f),
                                    Color.White.copy(alpha = if (isDark) 0.38f else 0.58f),
                                    Color.Transparent
                                ),
                                startX = catchlightInset,
                                endX = w - catchlightInset
                            ),
                            start = Offset(catchlightInset, 1.15.dp.toPx()),
                            end = Offset(w - catchlightInset, 1.15.dp.toPx()),
                            strokeWidth = 1.05.dp.toPx(),
                            cap = StrokeCap.Round
                        )

                        // Softer lower optical caustic catchlight
                        val bottomInset = (catchlightInset * 1.25f).coerceAtMost(w * 0.36f)
                        if (w - bottomInset * 2f > 6.dp.toPx()) {
                            drawLine(
                                brush = Brush.horizontalGradient(
                                    colors = listOf(
                                        Color.Transparent,
                                        causticColor.copy(alpha = if (isDark) 0.34f else 0.45f),
                                        Color.White.copy(alpha = if (isDark) 0.46f else 0.65f),
                                        causticColor.copy(alpha = if (isDark) 0.28f else 0.38f),
                                        Color.Transparent
                                    ),
                                    startX = bottomInset,
                                    endX = w - bottomInset
                                ),
                                start = Offset(bottomInset, h - 1.15.dp.toPx()),
                                end = Offset(w - bottomInset, h - 1.15.dp.toPx()),
                                strokeWidth = 0.9.dp.toPx(),
                                cap = StrokeCap.Round
                            )
                        }
                    }
                }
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
