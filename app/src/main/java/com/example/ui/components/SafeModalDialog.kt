package com.example.ui.components

import android.os.SystemClock
import android.view.WindowManager
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ProvideTextStyle
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.DialogWindowProvider
import androidx.core.view.WindowCompat

/**
 * Edge-to-edge safe full-screen modal overlay for Android 14/15/16+.
 *
 * Keyboard & Back-button guarantees:
 * 1. Configures the Dialog window with MATCH_PARENT + decorFitsSystemWindows(false) + ADJUST_RESIZE
 *    and combines Compose IME insets with native dialog/activity decorView IME insets so the modal
 *    container always shrinks cleanly ABOVE the soft keyboard and the active input remains visible.
 * 2. Sets dismissOnBackPress = false and routes system Back deterministically:
 *    - First Back press while the keyboard is visible ONLY closes the keyboard and clears focus.
 *    - Second Back press (once keyboard is hidden) closes the modal form via [onDismissRequest].
 */
@Composable
fun SafeModalDialog(
    onDismissRequest: () -> Unit,
    maxWidth: Dp = 540.dp,
    horizontalMargin: Dp = 14.dp,
    verticalMargin: Dp = 16.dp,
    content: @Composable (maxAvailableHeight: Dp) -> Unit
) {
    Dialog(
        onDismissRequest = onDismissRequest,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false,
            dismissOnBackPress = false
        )
    ) {
        val view = LocalView.current
        val density = LocalDensity.current
        val keyboardController = LocalSoftwareKeyboardController.current
        val focusManager = LocalFocusManager.current
        val dialogWindow = (view.parent as? DialogWindowProvider)?.window

        SideEffect {
            dialogWindow?.let { win ->
                WindowCompat.setDecorFitsSystemWindows(win, false)
                win.setLayout(
                    WindowManager.LayoutParams.MATCH_PARENT,
                    WindowManager.LayoutParams.MATCH_PARENT
                )
                win.setDimAmount(0f)
                @Suppress("DEPRECATION")
                win.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE)
            }
        }

        val imeBottomPx = rememberKeyboardBottomInsetPx()
        val imeBottomDp = with(density) { imeBottomPx.toDp() }
        val isKeyboardOpen = imeBottomPx > 0
        var lastImeVisibleMs by remember { mutableLongStateOf(0L) }
        if (isKeyboardOpen) {
            lastImeVisibleMs = SystemClock.elapsedRealtime()
        }

        // Base modal BackHandler (registered BEFORE content so inner sub-views can still intercept
        // when keyboard is closed, while synchronously checking live IME visibility before dismissing)
        BackHandler(enabled = true) {
            val imeVisibleNow = isKeyboardOpen || isSoftKeyboardCurrentlyVisible(view)
            val recentlyClosedIme = (SystemClock.elapsedRealtime() - lastImeVisibleMs) < 260L
            if (imeVisibleNow) {
                lastImeVisibleMs = SystemClock.elapsedRealtime()
                dismissSoftKeyboardNow(
                    view = view,
                    keyboardController = keyboardController,
                    focusManager = focusManager
                )
            } else if (!recentlyClosedIme) {
                onDismissRequest()
            }
        }

        val layoutDirection = LocalLayoutDirection.current
        val safePadding = WindowInsets.safeDrawing.asPaddingValues()

        val effectiveVerticalMargin = if (isKeyboardOpen) 6.dp else verticalMargin
        val hostTop = maxOf(safePadding.calculateTopPadding(), 20.dp) + effectiveVerticalMargin
        val hostBottom = maxOf(
            safePadding.calculateBottomPadding(),
            imeBottomDp,
            if (isKeyboardOpen) 0.dp else 16.dp
        ) + effectiveVerticalMargin
        val hostStart = safePadding.calculateLeftPadding(layoutDirection) + horizontalMargin
        val hostEnd = safePadding.calculateRightPadding(layoutDirection) + horizontalMargin

        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 0.58f))
        ) {
            // Outside scrim tap target
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = {
                            if (isKeyboardOpen || isSoftKeyboardCurrentlyVisible(view)) {
                                dismissSoftKeyboardNow(
                                    view = view,
                                    keyboardController = keyboardController,
                                    focusManager = focusManager
                                )
                            } else {
                                onDismissRequest()
                            }
                        }
                    )
            )

            // Safe-area bounded modal container strictly above the soft keyboard
            BoxWithConstraints(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(
                        start = hostStart,
                        top = hostTop,
                        end = hostEnd,
                        bottom = hostBottom
                    ),
                contentAlignment = Alignment.Center
            ) {
                val safeCardMaxHeight = (maxHeight - 4.dp).coerceAtLeast(180.dp)
                val safeCardMaxWidth = minOf(maxWidth, maxWidth.coerceAtMost(this.maxWidth))

                Box(
                    modifier = Modifier
                        .widthIn(max = safeCardMaxWidth)
                        .fillMaxWidth()
                        .heightIn(max = safeCardMaxHeight)
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            onClick = {}
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    content(safeCardMaxHeight)
                }
            }
        }

        // Registered LAST so IME dismissal takes highest priority even over inner sub-view BackHandlers
        KeyboardDismissOnBackHandler()
    }
}

/**
 * Keyboard-safe Material 3 AlertDialog replacement for dialogs containing text inputs or forms.
 * Keeps title and action buttons pinned while scrolling the body smoothly above the keyboard,
 * and enforces 1st Back = close keyboard, 2nd Back = close dialog.
 */
@Composable
fun SafeFormAlertDialog(
    onDismissRequest: () -> Unit,
    title: (@Composable () -> Unit)? = null,
    confirmButton: @Composable () -> Unit,
    dismissButton: (@Composable () -> Unit)? = null,
    maxWidth: Dp = 500.dp,
    scrollableContent: Boolean = true,
    text: @Composable () -> Unit
) {
    SafeModalDialog(
        onDismissRequest = onDismissRequest,
        maxWidth = maxWidth,
        horizontalMargin = 16.dp,
        verticalMargin = 14.dp
    ) { maxAvailableHeight ->
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = maxAvailableHeight),
            shape = RoundedCornerShape(28.dp),
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
            tonalElevation = 6.dp,
            shadowElevation = 14.dp
        ) {
            Column(
                modifier = Modifier.fillMaxWidth()
            ) {
                if (title != null) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 24.dp, end = 24.dp, top = 22.dp, bottom = 12.dp)
                    ) {
                        CompositionLocalProvider(
                            LocalContentColor provides MaterialTheme.colorScheme.onSurface
                        ) {
                            ProvideTextStyle(MaterialTheme.typography.headlineSmall) {
                                title()
                            }
                        }
                    }
                }

                Box(
                    modifier = Modifier
                        .weight(1f, fill = false)
                        .fillMaxWidth()
                        .let { base ->
                            if (scrollableContent) {
                                base.verticalScroll(rememberScrollState())
                            } else {
                                base
                            }
                        }
                        .padding(
                            start = 24.dp,
                            end = 24.dp,
                            top = if (title == null) 22.dp else 2.dp,
                            bottom = 8.dp
                        )
                ) {
                    CompositionLocalProvider(
                        LocalContentColor provides MaterialTheme.colorScheme.onSurfaceVariant
                    ) {
                        ProvideTextStyle(MaterialTheme.typography.bodyMedium) {
                            text()
                        }
                    }
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (dismissButton != null) {
                        dismissButton()
                    }
                    confirmButton()
                }
            }
        }
    }
}
