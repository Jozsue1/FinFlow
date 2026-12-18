package com.example.assistant

import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import com.example.ui.theme.MyApplicationTheme
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.cos
import kotlin.math.sin

private sealed interface DirectBoxVisualState {
    data object IdleTyping : DirectBoxVisualState
    data object Processing : DirectBoxVisualState
    data class RegisteredSuccess(val headline: String, val detail: String) : DirectBoxVisualState
    data class ErrorFeedback(val message: String) : DirectBoxVisualState
}

/**
 * Translucent top-anchored input bar launched immediately when the user taps the direct
 * input rectangle in the notification shade.
 *
 * Displays ONLY the direct text input rectangle and the Send button (no "Asistente" label,
 * no example placeholder text, and no intermediate button step), focuses the cursor immediately
 * with the soft keyboard open, and renders the animated registration effect right inside
 * the same input rectangle.
 */
class QuickCommandInputActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        window.setSoftInputMode(
            WindowManager.LayoutParams.SOFT_INPUT_STATE_ALWAYS_VISIBLE or
                WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE
        )

        setContent {
            MyApplicationTheme {
                DirectQuickCommandInputOverlay(
                    onDismiss = {
                        finish()
                        overridePendingTransition(0, android.R.anim.fade_out)
                    }
                )
            }
        }
    }

    override fun onResume() {
        super.onResume()
        window.setSoftInputMode(
            WindowManager.LayoutParams.SOFT_INPUT_STATE_ALWAYS_VISIBLE or
                WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE
        )
        WindowInsetsControllerCompat(window, window.decorView)
            .show(WindowInsetsCompat.Type.ime())
    }
}

@Composable
private fun DirectQuickCommandInputOverlay(
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val view = LocalView.current
    val keyboardController = LocalSoftwareKeyboardController.current
    val focusRequester = remember { FocusRequester() }
    val coroutineScope = rememberCoroutineScope()

    var commandText by remember { mutableStateOf("") }
    var visualState by remember { mutableStateOf<DirectBoxVisualState>(DirectBoxVisualState.IdleTyping) }

    // Burst animation progress (0f -> 1f) inside the input rectangle upon registration
    val burstProgress = remember { Animatable(0f) }

    // Auto-focus and open IME immediately when the rectangle appears
    LaunchedEffect(Unit) {
        focusRequester.requestFocus()
        keyboardController?.show()
        delay(60L)
        focusRequester.requestFocus()
        keyboardController?.show()
        (context as? ComponentActivity)?.window?.let { win ->
            WindowInsetsControllerCompat(win, view).show(WindowInsetsCompat.Type.ime())
        }
    }

    fun submitCurrentCommand() {
        val trimmed = commandText.trim()
        if (trimmed.isBlank() || visualState is DirectBoxVisualState.Processing) return

        coroutineScope.launch {
            visualState = DirectBoxVisualState.Processing
            val outcome = QuickCommandNotificationManager.executeCommandDirect(
                context = context,
                rawCommandText = trimmed
            )

            if (!outcome.isError) {
                val headline = QuickCommandNotificationManager.resolveSuccessAnimatedTitle(outcome)
                val detail = QuickCommandNotificationManager.buildSingleLineBoxFeedback(outcome)
                visualState = DirectBoxVisualState.RegisteredSuccess(
                    headline = headline,
                    detail = detail
                )
                burstProgress.snapTo(0f)
                burstProgress.animateTo(
                    targetValue = 1f,
                    animationSpec = tween(durationMillis = 720, easing = FastOutSlowInEasing)
                )
                delay(850L)
                commandText = ""
                onDismiss()
            } else {
                val errorSingleLine = QuickCommandNotificationManager.buildSingleLineBoxFeedback(outcome)
                visualState = DirectBoxVisualState.ErrorFeedback(errorSingleLine)
                delay(1800L)
                visualState = DirectBoxVisualState.IdleTyping
                delay(40L)
                focusRequester.requestFocus()
                keyboardController?.show()
            }
        }
    }

    val isSuccess = visualState is DirectBoxVisualState.RegisteredSuccess
    val isError = visualState is DirectBoxVisualState.ErrorFeedback
    val isProcessing = visualState is DirectBoxVisualState.Processing

    val boxBackgroundColor by animateColorAsState(
        targetValue = when {
            isSuccess -> Color(0xFF064E3B)
            isError -> Color(0xFF450A0A)
            else -> Color(0xFF1E293B)
        },
        animationSpec = tween(240),
        label = "box_bg_color"
    )

    val boxBorderColor by animateColorAsState(
        targetValue = when {
            isSuccess -> Color(0xFF10B981)
            isError -> Color(0xFFEF4444)
            isProcessing -> Color(0xFF818CF8)
            else -> Color(0xFF4F46E5)
        },
        animationSpec = tween(240),
        label = "box_border_color"
    )

    val sendButtonColor by animateColorAsState(
        targetValue = when {
            isSuccess -> Color(0xFF10B981)
            isError -> Color(0xFFEF4444)
            commandText.isNotBlank() -> Color(0xFF4F46E5)
            else -> Color(0xFF334155)
        },
        animationSpec = tween(200),
        label = "send_btn_color"
    )

    val boxScale by animateFloatAsState(
        targetValue = if (isSuccess) 1.02f else 1f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMedium
        ),
        label = "box_scale"
    )

    val infiniteTransition = rememberInfiniteTransition(label = "processing_sweep")
    val sweepFraction by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(900, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "sweep_fraction"
    )

    val dismissBackdropInteraction = remember { MutableInteractionSource() }
    val consumeBoxInteraction = remember { MutableInteractionSource() }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .clickable(
                interactionSource = dismissBackdropInteraction,
                indication = null,
                onClick = onDismiss
            )
            .statusBarsPadding()
            .imePadding()
            .padding(horizontal = 12.dp, vertical = 10.dp),
        contentAlignment = Alignment.TopCenter
    ) {
        // ONLY the direct input rectangle and the Send button
        Box(
            modifier = Modifier
                .widthIn(max = 560.dp)
                .fillMaxWidth()
                .scale(boxScale)
                .shadow(
                    elevation = 16.dp,
                    shape = RoundedCornerShape(24.dp),
                    ambientColor = boxBorderColor,
                    spotColor = boxBorderColor
                )
                .clip(RoundedCornerShape(24.dp))
                .background(boxBackgroundColor)
                .border(
                    width = if (isSuccess) 2.dp else 1.5.dp,
                    color = boxBorderColor,
                    shape = RoundedCornerShape(24.dp)
                )
                .clickable(
                    interactionSource = consumeBoxInteraction,
                    indication = null
                ) {
                    if (visualState is DirectBoxVisualState.IdleTyping) {
                        focusRequester.requestFocus()
                        keyboardController?.show()
                    }
                }
                .testTag("direct_quick_command_input_box")
        ) {
            // Animated shimmer sweep & particle burst rendered directly inside the input rectangle
            if (isProcessing || isSuccess) {
                Canvas(
                    modifier = Modifier
                        .matchParentSize()
                ) {
                    if (isProcessing) {
                        val sweepX = size.width * sweepFraction
                        drawRect(
                            brush = Brush.horizontalGradient(
                                colors = listOf(
                                    Color.Transparent,
                                    Color(0xFF6366F1).copy(alpha = 0.28f),
                                    Color(0xFF38BDF8).copy(alpha = 0.35f),
                                    Color.Transparent
                                ),
                                startX = sweepX - size.width * 0.45f,
                                endX = sweepX + size.width * 0.45f
                            )
                        )
                    }

                    if (isSuccess) {
                        val p = burstProgress.value
                        // Expanding emerald wave across the input rectangle
                        drawRect(
                            brush = Brush.horizontalGradient(
                                colors = listOf(
                                    Color(0xFF10B981).copy(alpha = (1f - p) * 0.35f),
                                    Color(0xFF34D399).copy(alpha = (1f - p) * 0.45f),
                                    Color.Transparent
                                ),
                                startX = 0f,
                                endX = size.width * (0.25f + 0.95f * p)
                            )
                        )

                        // Sparkle ring burst around the right side / send icon area
                        val center = Offset(size.width - 28.dp.toPx(), size.height / 2f)
                        val maxRadius = 44.dp.toPx()
                        drawCircle(
                            color = Color(0xFF34D399).copy(alpha = (1f - p) * 0.65f),
                            radius = maxRadius * p,
                            center = center,
                            style = Stroke(width = 3.dp.toPx() * (1f - p * 0.5f))
                        )

                        val particleCount = 8
                        for (i in 0 until particleCount) {
                            val angleRad = Math.toRadians((i * (360.0 / particleCount)))
                            val dist = (12.dp.toPx() + 26.dp.toPx() * p)
                            val px = center.x + (cos(angleRad) * dist).toFloat()
                            val py = center.y + (sin(angleRad) * dist).toFloat()
                            drawCircle(
                                color = Color(0xFFA7F3D0).copy(alpha = (1f - p)),
                                radius = 3.dp.toPx() * (1f - p * 0.4f),
                                center = Offset(px, py)
                            )
                        }
                    }
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .padding(start = 18.dp, end = 7.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Box(
                    modifier = Modifier.weight(1f),
                    contentAlignment = Alignment.CenterStart
                ) {
                    when (val state = visualState) {
                        is DirectBoxVisualState.IdleTyping,
                        is DirectBoxVisualState.Processing -> {
                            BasicTextField(
                                value = commandText,
                                onValueChange = {
                                    if (visualState is DirectBoxVisualState.IdleTyping) {
                                        commandText = it
                                    }
                                },
                                enabled = visualState is DirectBoxVisualState.IdleTyping,
                                singleLine = true,
                                textStyle = TextStyle(
                                    color = Color(0xFFF8FAFC),
                                    fontSize = 15.sp,
                                    fontWeight = FontWeight.Medium
                                ),
                                cursorBrush = SolidColor(Color(0xFF818CF8)),
                                keyboardOptions = KeyboardOptions(
                                    capitalization = KeyboardCapitalization.Sentences,
                                    imeAction = ImeAction.Send
                                ),
                                keyboardActions = KeyboardActions(
                                    onSend = { submitCurrentCommand() },
                                    onDone = { submitCurrentCommand() }
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .focusRequester(focusRequester)
                                    .testTag("direct_quick_command_textfield")
                            )
                        }

                        is DirectBoxVisualState.RegisteredSuccess -> {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = "${state.headline} • ${state.detail}",
                                    color = Color(0xFFECFDF5),
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }

                        is DirectBoxVisualState.ErrorFeedback -> {
                            Text(
                                text = state.message,
                                color = Color(0xFFFECACA),
                                fontSize = 13.sp,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }

                // Direct Send / Animated Check button inside the right edge of the rectangle
                IconButton(
                    onClick = { submitCurrentCommand() },
                    enabled = commandText.isNotBlank() && visualState is DirectBoxVisualState.IdleTyping,
                    modifier = Modifier
                        .size(36.dp)
                        .clip(CircleShape)
                        .background(sendButtonColor)
                        .testTag("direct_quick_command_send_button")
                ) {
                    AnimatedContent(
                        targetState = visualState,
                        transitionSpec = {
                            (scaleIn(
                                animationSpec = spring(
                                    dampingRatio = Spring.DampingRatioMediumBouncy,
                                    stiffness = Spring.StiffnessMedium
                                )
                            ) + fadeIn(tween(150))) togetherWith fadeOut(tween(120))
                        },
                        label = "send_icon_transition"
                    ) { state ->
                        when (state) {
                            is DirectBoxVisualState.Processing -> {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(18.dp),
                                    color = Color.White,
                                    strokeWidth = 2.dp
                                )
                            }

                            is DirectBoxVisualState.RegisteredSuccess -> {
                                Icon(
                                    imageVector = Icons.Default.Check,
                                    contentDescription = "Registrado",
                                    tint = Color.White,
                                    modifier = Modifier.size(20.dp)
                                )
                            }

                            is DirectBoxVisualState.ErrorFeedback -> {
                                Icon(
                                    imageVector = Icons.Default.ErrorOutline,
                                    contentDescription = "Error",
                                    tint = Color.White,
                                    modifier = Modifier.size(18.dp)
                                )
                            }

                            is DirectBoxVisualState.IdleTyping -> {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.Send,
                                    contentDescription = "Enviar",
                                    tint = Color.White,
                                    modifier = Modifier.size(17.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
