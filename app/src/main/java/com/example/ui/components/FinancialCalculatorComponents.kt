package com.example.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Backspace
import androidx.compose.material.icons.filled.Calculate
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.isDarkThemeActive
import java.math.BigDecimal

/**
 * Spring-animated sliding segmented pill switcher ("Calculadora" <-> "Contar Billetes").
 */
@Composable
internal fun CalcSlidingTabSwitcher(
    selectedTab: Int,
    onSelectTab: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val isDark = isDarkThemeActive
    val trackBg = if (isDark) Color(0xFF141C2B) else Color(0xFFE2E8F0).copy(alpha = 0.72f)
    val trackBorder = if (isDark) Color(0xFF26334A) else Color(0xFFCBD5E1)
    val activePillColor = if (isDark) Color(0xFF2563EB) else Color(0xFF0F172A)

    BoxWithConstraints(
        modifier = modifier
            .fillMaxWidth()
            .height(48.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(trackBg)
            .border(1.dp, trackBorder, RoundedCornerShape(16.dp))
            .padding(4.dp)
    ) {
        val halfWidth = maxWidth / 2
        val indicatorOffset by animateDpAsState(
            targetValue = if (selectedTab == 0) 0.dp else halfWidth,
            animationSpec = spring(
                dampingRatio = 0.78f,
                stiffness = Spring.StiffnessMediumLow
            ),
            label = "calc_tab_slider_offset"
        )

        // Sliding active pill
        Box(
            modifier = Modifier
                .offset(x = indicatorOffset)
                .width(halfWidth)
                .fillMaxHeight()
                .shadow(
                    elevation = 4.dp,
                    shape = RoundedCornerShape(12.dp),
                    ambientColor = activePillColor.copy(alpha = 0.35f),
                    spotColor = activePillColor.copy(alpha = 0.4f)
                )
                .clip(RoundedCornerShape(12.dp))
                .background(
                    Brush.horizontalGradient(
                        colors = if (isDark) {
                            listOf(Color(0xFF2563EB), Color(0xFF1D4ED8))
                        } else {
                            listOf(Color(0xFF0F172A), Color(0xFF1E293B))
                        }
                    )
                )
        )

        Row(modifier = Modifier.fillMaxSize()) {
            val calcContentColor by animateColorAsState(
                targetValue = if (selectedTab == 0) Color.White else MaterialTheme.colorScheme.onSurfaceVariant,
                animationSpec = tween(180),
                label = "calc_tab_0_tint"
            )
            val billsContentColor by animateColorAsState(
                targetValue = if (selectedTab == 1) Color.White else MaterialTheme.colorScheme.onSurfaceVariant,
                animationSpec = tween(180),
                label = "calc_tab_1_tint"
            )

            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .clip(RoundedCornerShape(12.dp))
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = { onSelectTab(0) }
                    )
                    .testTag("calc_tab_calculator"),
                contentAlignment = Alignment.Center
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Calculate,
                        contentDescription = null,
                        tint = calcContentColor,
                        modifier = Modifier.size(17.dp)
                    )
                    Text(
                        text = "Calculadora",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.ExtraBold,
                        color = calcContentColor
                    )
                }
            }

            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .clip(RoundedCornerShape(12.dp))
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = { onSelectTab(1) }
                    )
                    .testTag("calc_tab_bill_counter"),
                contentAlignment = Alignment.Center
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Payments,
                        contentDescription = null,
                        tint = billsContentColor,
                        modifier = Modifier.size(17.dp)
                    )
                    Text(
                        text = "Contar Billetes",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.ExtraBold,
                        color = billsContentColor
                    )
                }
            }
        }
    }
}

/**
 * High-contrast OLED Studio Display bezel with smooth font scaling, auto-scroll,
 * animated `=` result commit pop, live continuous evaluation preview, memory pill,
 * and one-tap clipboard copy with animated confirmation.
 */
@Composable
internal fun CalcPrecisionOledDisplay(
    displayExpr: String,
    lastEvaluatedFormula: String,
    previewText: String,
    errorMessage: String?,
    justEvaluated: Boolean,
    evalCommitSeq: Int,
    memoryValue: BigDecimal,
    copiedFeedbackActive: Boolean,
    onRecallMemory: () -> Unit,
    onCopyResult: () -> Unit,
    modifier: Modifier = Modifier
) {
    val hasMemory = memoryValue.compareTo(BigDecimal.ZERO) != 0
    val exprScrollState = rememberScrollState()

    LaunchedEffect(displayExpr) {
        exprScrollState.animateScrollTo(exprScrollState.maxValue)
    }

    val targetFontSizeSp = when {
        displayExpr.length > 18 -> 22f
        displayExpr.length > 13 -> 27f
        displayExpr.length > 9 -> 32f
        else -> 38f
    }
    val animatedFontSizeSp by animateFloatAsState(
        targetValue = targetFontSizeSp,
        animationSpec = spring(
            dampingRatio = 0.85f,
            stiffness = Spring.StiffnessMedium
        ),
        label = "calc_display_font_size"
    )
    val mainNumberColor by animateColorAsState(
        targetValue = when {
            errorMessage != null -> Color(0xFFFB7185)
            justEvaluated -> Color(0xFF34D399)
            else -> Color(0xFFF8FAFC)
        },
        animationSpec = tween(220),
        label = "calc_display_num_color"
    )

    Box(
        modifier = modifier
            .fillMaxWidth()
            .shadow(
                elevation = 8.dp,
                shape = RoundedCornerShape(22.dp),
                ambientColor = Color.Black.copy(alpha = 0.35f),
                spotColor = Color.Black.copy(alpha = 0.45f)
            )
            .clip(RoundedCornerShape(22.dp))
            .background(
                Brush.verticalGradient(
                    colors = listOf(
                        Color(0xFF0A101D),
                        Color(0xFF111A2C),
                        Color(0xFF0D1422)
                    )
                )
            )
            .border(
                width = 1.dp,
                brush = Brush.verticalGradient(
                    colors = listOf(
                        Color.White.copy(alpha = 0.14f),
                        Color.White.copy(alpha = 0.04f)
                    )
                ),
                shape = RoundedCornerShape(22.dp)
            )
            .testTag("calc_display_screen")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            horizontalAlignment = Alignment.End
        ) {
            // Top Utility Row: Memory Badge + Copy Action
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    AnimatedVisibility(
                        visible = hasMemory,
                        enter = scaleIn(spring(dampingRatio = 0.72f)) + fadeIn(),
                        exit = scaleOut() + fadeOut()
                    ) {
                        Surface(
                            onClick = onRecallMemory,
                            shape = RoundedCornerShape(8.dp),
                            color = Color(0xFF1E3A8A).copy(alpha = 0.65f),
                            border = BorderStroke(1.dp, Color(0xFF60A5FA).copy(alpha = 0.45f))
                        ) {
                            Text(
                                text = "M $${FinancialCalculatorEngine.formatBigDecimal(memoryValue)}",
                                style = MaterialTheme.typography.labelSmall,
                                fontFamily = JetBrainsMonoFamily,
                                fontWeight = FontWeight.Bold,
                                color = Color(0xFFBFDBFE),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                        }
                    }

                    AnimatedContent(
                        targetState = lastEvaluatedFormula,
                        transitionSpec = {
                            (slideInVertically { it / 2 } + fadeIn(tween(180))) togetherWith
                                (slideOutVertically { -it / 2 } + fadeOut(tween(120)))
                        },
                        label = "calc_formula_tape_anim",
                        modifier = Modifier.weight(1f)
                    ) { formulaText ->
                        Text(
                            text = formulaText,
                            style = MaterialTheme.typography.labelMedium,
                            fontFamily = JetBrainsMonoFamily,
                            color = Color(0xFF94A3B8),
                            textAlign = TextAlign.End,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }

                Spacer(modifier = Modifier.width(8.dp))

                // One-tap Copy Result Pill
                val copyBg by animateColorAsState(
                    targetValue = if (copiedFeedbackActive) {
                        Color(0xFF065F46)
                    } else {
                        Color.White.copy(alpha = 0.08f)
                    },
                    animationSpec = tween(180),
                    label = "calc_copy_bg"
                )
                Surface(
                    onClick = onCopyResult,
                    shape = RoundedCornerShape(10.dp),
                    color = copyBg,
                    border = BorderStroke(
                        1.dp,
                        if (copiedFeedbackActive) Color(0xFF34D399).copy(alpha = 0.6f) else Color.White.copy(alpha = 0.12f)
                    ),
                    modifier = Modifier.testTag("calc_copy_result_button")
                ) {
                    AnimatedContent(
                        targetState = copiedFeedbackActive,
                        transitionSpec = {
                            (scaleIn(spring(dampingRatio = 0.7f)) + fadeIn(tween(140))) togetherWith
                                (scaleOut() + fadeOut(tween(100)))
                        },
                        label = "calc_copy_icon_anim"
                    ) { copied ->
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = if (copied) Icons.Default.Check else Icons.Default.ContentCopy,
                                contentDescription = "Copiar resultado",
                                tint = if (copied) Color(0xFF6EE7B7) else Color(0xFFCBD5E1),
                                modifier = Modifier.size(13.dp)
                            )
                            Text(
                                text = if (copied) "Copiado" else "Copiar",
                                style = MaterialTheme.typography.labelSmall,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                color = if (copied) Color(0xFF6EE7B7) else Color(0xFFCBD5E1)
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Primary Animated Numeric Readout (pops smoothly on `=`)
            AnimatedContent(
                targetState = evalCommitSeq,
                transitionSpec = {
                    (slideInVertically(
                        animationSpec = spring(dampingRatio = 0.76f, stiffness = Spring.StiffnessMediumLow)
                    ) { it / 2 } + fadeIn(tween(180)) + scaleIn(initialScale = 0.94f)) togetherWith
                        (slideOutVertically { -it / 3 } + fadeOut(tween(110)))
                },
                label = "calc_eval_commit_anim",
                modifier = Modifier.fillMaxWidth()
            ) { _ ->
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(exprScrollState),
                    contentAlignment = Alignment.CenterEnd
                ) {
                    Text(
                        text = displayExpr,
                        style = MaterialTheme.typography.headlineLarge.copy(
                            fontSize = animatedFontSizeSp.sp,
                            lineHeight = (animatedFontSizeSp + 6f).sp,
                            letterSpacing = (-0.5).sp
                        ),
                        fontFamily = JetBrainsMonoFamily,
                        fontWeight = FontWeight.ExtraBold,
                        color = mainNumberColor,
                        textAlign = TextAlign.End,
                        maxLines = 1,
                        softWrap = false,
                        modifier = Modifier.testTag("calc_main_expression_text")
                    )
                }
            }

            Spacer(modifier = Modifier.height(6.dp))

            // Continuous Live Preview / Error Line
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(22.dp),
                contentAlignment = Alignment.CenterEnd
            ) {
                androidx.compose.animation.AnimatedVisibility(
                    visible = previewText.isNotEmpty(),
                    enter = fadeIn(tween(150)) + slideInVertically { it / 2 },
                    exit = fadeOut(tween(110))
                ) {
                    Text(
                        text = previewText,
                        style = MaterialTheme.typography.titleSmall,
                        fontFamily = JetBrainsMonoFamily,
                        fontWeight = FontWeight.Bold,
                        color = if (errorMessage != null) Color(0xFFFB7185) else Color(0xFF34D399),
                        textAlign = TextAlign.End,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.testTag("calc_live_preview_text")
                    )
                }
            }
        }
    }
}

/**
 * Tactile spring-animated chip for Memory (`MC`, `MR`, `M−`, `M+`) and quick financial actions (`+IVA`).
 */
@Composable
internal fun CalcTactileUtilityChip(
    label: String,
    enabled: Boolean,
    highlighted: Boolean = false,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    testTag: String? = null
) {
    val isDark = isDarkThemeActive
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()

    val scale by animateFloatAsState(
        targetValue = if (isPressed && enabled) 0.91f else 1f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessHigh
        ),
        label = "calc_chip_scale"
    )
    val bgColor by animateColorAsState(
        targetValue = when {
            !enabled -> if (isDark) Color(0xFF141C2B).copy(alpha = 0.45f) else Color(0xFFE2E8F0).copy(alpha = 0.45f)
            highlighted -> if (isDark) Color(0xFF1E3A8A).copy(alpha = 0.72f) else Color(0xFFDBEAFE)
            isPressed -> if (isDark) Color(0xFF283548) else Color(0xFFCBD5E1)
            else -> if (isDark) Color(0xFF182235) else Color(0xFFF1F5F9)
        },
        animationSpec = tween(140),
        label = "calc_chip_bg"
    )
    val textColor = when {
        !enabled -> MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.35f)
        highlighted -> if (isDark) Color(0xFF93C5FD) else Color(0xFF1D4ED8)
        else -> MaterialTheme.colorScheme.onSurface
    }

    Box(
        modifier = modifier
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .height(38.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(bgColor)
            .border(
                width = 1.dp,
                color = if (highlighted && enabled) {
                    Color(0xFF3B82F6).copy(alpha = 0.45f)
                } else {
                    MaterialTheme.colorScheme.outlineVariant.copy(alpha = if (enabled) 0.55f else 0.25f)
                },
                shape = RoundedCornerShape(12.dp)
            )
            .clickable(
                enabled = enabled,
                interactionSource = interactionSource,
                indication = ripple(bounded = true),
                onClick = onClick
            )
            .let { if (testTag != null) it.testTag(testTag) else it },
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            fontFamily = JetBrainsMonoFamily,
            fontWeight = FontWeight.ExtraBold,
            color = textColor,
            maxLines = 1
        )
    }
}

/**
 * Tactile Backspace key with spring press physics; tap deletes one character, long-press clears all.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun CalcTactileBackspaceKey(
    onBackspace: () -> Unit,
    onLongClearAll: () -> Unit,
    modifier: Modifier = Modifier
) {
    val isDark = isDarkThemeActive
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()

    val scale by animateFloatAsState(
        targetValue = if (isPressed) 0.90f else 1f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessHigh
        ),
        label = "calc_backspace_scale"
    )
    val cornerDp by animateDpAsState(
        targetValue = if (isPressed) 9.dp else 12.dp,
        animationSpec = spring(stiffness = Spring.StiffnessHigh),
        label = "calc_backspace_corner"
    )
    val bgColor by animateColorAsState(
        targetValue = if (isPressed) {
            if (isDark) Color(0xFF7F1D1D) else Color(0xFFFECACA)
        } else {
            if (isDark) Color(0xFF3F1D26) else Color(0xFFFEE2E2)
        },
        animationSpec = tween(130),
        label = "calc_backspace_bg"
    )

    Box(
        modifier = modifier
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .height(38.dp)
            .clip(RoundedCornerShape(cornerDp))
            .background(bgColor)
            .border(
                width = 1.dp,
                color = Color(0xFFEF4444).copy(alpha = if (isDark) 0.35f else 0.28f),
                shape = RoundedCornerShape(cornerDp)
            )
            .combinedClickable(
                interactionSource = interactionSource,
                indication = ripple(bounded = true),
                onClick = onBackspace,
                onLongClick = onLongClearAll
            )
            .testTag("calc_btn_backspace"),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = Icons.AutoMirrored.Filled.Backspace,
            contentDescription = "Borrar último dígito (mantén pulsado para limpiar)",
            tint = if (isDark) Color(0xFFFCA5A5) else Color(0xFFB91C1C),
            modifier = Modifier.size(18.dp)
        )
    }
}

enum class CalcKeyRole {
    DIGIT,
    FUNCTION,
    CLEAR,
    OPERATOR,
    EQUALS
}

/**
 * Material 3 Expressive morphing calculator key:
 * - Physics-based spring compression (`0.90f`) on press.
 * - Dynamic corner morphing (`24.dp` rounded pill -> `12.dp` crisp squircle while pressed).
 * - Armed operator illumination when the operator is currently active at the end of the expression.
 * - Tactile elevation and ripple feedback.
 */
@Composable
internal fun ExpressiveCalcKeyButton(
    label: String,
    role: CalcKeyRole,
    isArmedOperator: Boolean = false,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    height: Dp = 56.dp,
    testTag: String
) {
    val isDark = isDarkThemeActive
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()

    val scale by animateFloatAsState(
        targetValue = if (isPressed) 0.90f else 1f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMedium
        ),
        label = "calc_key_scale_$label"
    )
    val cornerRadius by animateDpAsState(
        targetValue = when {
            isPressed -> 12.dp
            role == CalcKeyRole.EQUALS -> 22.dp
            else -> 24.dp
        },
        animationSpec = spring(
            dampingRatio = 0.72f,
            stiffness = Spring.StiffnessMediumLow
        ),
        label = "calc_key_corner_$label"
    )

    val idleBg = when (role) {
        CalcKeyRole.DIGIT -> if (isDark) Color(0xFF1A2334) else Color.White
        CalcKeyRole.FUNCTION -> if (isDark) Color(0xFF243247) else Color(0xFFE2E8F0)
        CalcKeyRole.CLEAR -> if (isDark) Color(0xFF451A22) else Color(0xFFFEE2E2)
        CalcKeyRole.OPERATOR -> if (isArmedOperator) {
            Color(0xFF38BDF8)
        } else {
            if (isDark) Color(0xFF1E3A8A) else Color(0xFFDBEAFE)
        }
        CalcKeyRole.EQUALS -> Color(0xFF10B981)
    }
    val pressedBg = when (role) {
        CalcKeyRole.DIGIT -> if (isDark) Color(0xFF26344C) else Color(0xFFE2E8F0)
        CalcKeyRole.FUNCTION -> if (isDark) Color(0xFF334155) else Color(0xFFCBD5E1)
        CalcKeyRole.CLEAR -> if (isDark) Color(0xFF7F1D1D) else Color(0xFFFECACA)
        CalcKeyRole.OPERATOR -> Color(0xFF2563EB)
        CalcKeyRole.EQUALS -> Color(0xFF059669)
    }

    val animatedBg by animateColorAsState(
        targetValue = if (isPressed) pressedBg else idleBg,
        animationSpec = tween(durationMillis = 120, easing = FastOutSlowInEasing),
        label = "calc_key_bg_$label"
    )

    val animatedTextColor by animateColorAsState(
        targetValue = when (role) {
            CalcKeyRole.DIGIT -> if (isDark) Color(0xFFF8FAFC) else Color(0xFF0F172A)
            CalcKeyRole.FUNCTION -> if (isDark) Color(0xFFCBD5E1) else Color(0xFF334155)
            CalcKeyRole.CLEAR -> if (isDark) Color(0xFFFCA5A5) else Color(0xFFDC2626)
            CalcKeyRole.OPERATOR -> when {
                isPressed -> Color.White
                isArmedOperator -> Color(0xFF0F172A)
                isDark -> Color(0xFF93C5FD)
                else -> Color(0xFF1D4ED8)
            }
            CalcKeyRole.EQUALS -> Color.White
        },
        animationSpec = tween(durationMillis = 120),
        label = "calc_key_text_$label"
    )

    val borderColor = when {
        role == CalcKeyRole.EQUALS -> Color(0xFF34D399).copy(alpha = 0.55f)
        role == CalcKeyRole.OPERATOR && isArmedOperator -> Color.White.copy(alpha = 0.75f)
        role == CalcKeyRole.OPERATOR -> Color(0xFF3B82F6).copy(alpha = if (isDark) 0.45f else 0.30f)
        role == CalcKeyRole.CLEAR -> Color(0xFFEF4444).copy(alpha = if (isDark) 0.35f else 0.25f)
        isDark -> Color.White.copy(alpha = 0.08f)
        else -> Color(0xFFCBD5E1).copy(alpha = 0.75f)
    }

    val shape = RoundedCornerShape(cornerRadius)
    val shadowElev = when {
        isPressed -> 1.dp
        role == CalcKeyRole.EQUALS -> 6.dp
        role == CalcKeyRole.OPERATOR && isArmedOperator -> 6.dp
        isDark -> 2.dp
        else -> 3.dp
    }

    Box(
        modifier = modifier
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .height(height)
            .shadow(
                elevation = shadowElev,
                shape = shape,
                ambientColor = if (role == CalcKeyRole.EQUALS) Color(0xFF10B981).copy(alpha = 0.45f) else Color.Black.copy(alpha = 0.22f),
                spotColor = if (role == CalcKeyRole.EQUALS) Color(0xFF10B981).copy(alpha = 0.55f) else Color.Black.copy(alpha = 0.25f)
            )
            .clip(shape)
            .then(
                if (role == CalcKeyRole.EQUALS) {
                    Modifier.background(
                        Brush.verticalGradient(
                            colors = if (isPressed) {
                                listOf(Color(0xFF059669), Color(0xFF047857))
                            } else {
                                listOf(Color(0xFF10B981), Color(0xFF059669))
                            }
                        )
                    )
                } else {
                    Modifier.background(animatedBg)
                }
            )
            .border(width = 1.dp, color = borderColor, shape = shape)
            .clickable(
                interactionSource = interactionSource,
                indication = ripple(
                    bounded = true,
                    color = if (role == CalcKeyRole.EQUALS || role == CalcKeyRole.OPERATOR) Color.White else MaterialTheme.colorScheme.primary
                ),
                onClick = onClick
            )
            .testTag(testTag),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.titleLarge.copy(
                fontSize = when {
                    label.length >= 2 -> 18.sp
                    role == CalcKeyRole.OPERATOR || role == CalcKeyRole.EQUALS -> 24.sp
                    else -> 21.sp
                }
            ),
            fontFamily = JetBrainsMonoFamily,
            fontWeight = FontWeight.ExtraBold,
            color = animatedTextColor
        )
    }
}

/**
 * Tactile spring-animated circular stepper button for Bill Counter (preserves 48.dp accessibility target).
 */
@Composable
internal fun CalcSpringStepperButton(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    contentDescription: String,
    containerColor: Color,
    contentColor: Color,
    borderColor: Color? = null,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (isPressed) 0.86f else 1f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessHigh
        ),
        label = "bill_stepper_scale"
    )

    Box(
        modifier = modifier
            .minimumInteractiveComponentSize()
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .size(34.dp)
            .clip(RoundedCornerShape(11.dp))
            .background(containerColor)
            .let {
                if (borderColor != null) it.border(1.dp, borderColor, RoundedCornerShape(11.dp)) else it
            }
            .clickable(
                interactionSource = interactionSource,
                indication = ripple(bounded = true),
                onClick = onClick
            ),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = contentColor,
            modifier = Modifier.size(16.dp)
        )
    }
}
