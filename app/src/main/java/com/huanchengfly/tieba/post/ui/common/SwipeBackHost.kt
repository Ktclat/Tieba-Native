package com.huanchengfly.tieba.post.ui.common

import androidx.activity.BackEventCompat
import androidx.activity.compose.LocalOnBackPressedDispatcherOwner
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.tween
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.systemGestures
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogWindowProvider
import kotlin.math.abs

internal fun backGestureStart(x: Float, width: Int, systemEdge: Float, strip: Float, wide: Boolean): Boolean =
    x in systemEdge..(if (wide) width * .45f else minOf(width * .45f, systemEdge + strip))

internal fun isBackDrag(horizontal: Float, vertical: Float, slop: Float): Boolean =
    horizontal > slop && horizontal > abs(vertical) * 1.25f

internal fun isDifferentDrag(horizontal: Float, vertical: Float, slop: Float): Boolean =
    horizontal < -slop || abs(vertical) > slop && abs(vertical) >= horizontal

/** The narrow area inside the system gesture inset reserves Back on pages that contain pagers. */
@Composable
internal fun SwipeBackHost(
    modifier: Modifier = Modifier,
    wideTouchArea: Boolean = false,
    overlayDismiss: (() -> Unit)? = null,
    content: @Composable () -> Unit,
) {
    val dispatcher = LocalOnBackPressedDispatcherOwner.current?.onBackPressedDispatcher
    val keyboard = LocalSoftwareKeyboardController.current
    val density = LocalDensity.current
    val leftInset = WindowInsets.systemGestures.getLeft(density, LocalLayoutDirection.current)
    val imeVisible by rememberUpdatedState(WindowInsets.ime.getBottom(density) > 0)
    val isOverlay = overlayDismiss != null
    val dismiss by rememberUpdatedState(overlayDismiss)
    var progress by remember { mutableFloatStateOf(0f) }
    var dragging by remember { mutableStateOf(false) }
    var finishing by remember { mutableStateOf(false) }
    var settleRequest by remember { mutableIntStateOf(0) }
    LaunchedEffect(dragging, settleRequest) {
        if (!isOverlay || dragging || progress == 0f && !finishing) return@LaunchedEffect
        animate(progress, if (finishing) 1f else 0f, animationSpec = tween(180)) { value, _ -> progress = value }
        if (finishing) dismiss?.invoke()
    }
    val gestures = Modifier.pointerInput(dispatcher, keyboard, leftInset, wideTouchArea, isOverlay) {
        val edge = maxOf(24.dp.toPx(), leftInset.toFloat())
        val strip = 56.dp.toPx()
        val slop = viewConfiguration.touchSlop
        val threshold = 84.dp.toPx()
        awaitEachGesture {
            val pass = PointerEventPass.Initial
            val down = awaitFirstDown(requireUnconsumed = false, pass = pass)
            val start = down.position
            if (finishing || !backGestureStart(start.x, size.width, edge, strip, wideTouchArea)) return@awaitEachGesture
            val closeKeyboard = imeVisible
            if (!isOverlay && !closeKeyboard && dispatcher?.hasEnabledCallbacks() != true) return@awaitEachGesture
            var captured = false
            var committed = false
            try {
                while (true) {
                    val change = awaitPointerEvent(pass).changes.singleOrNull()?.takeIf { it.id == down.id } ?: break
                    if (change.isConsumed) break
                    val delta = change.position - start
                    if (!captured && isDifferentDrag(delta.x, delta.y, slop)) break
                    if (!change.pressed) {
                        if (captured && isBackDrag(delta.x, delta.y, threshold)) {
                            change.consume()
                            committed = true
                            when {
                                closeKeyboard -> keyboard?.hide()
                                isOverlay -> finishing = true
                                else -> dispatcher?.onBackPressed()
                            }
                        }
                        break
                    }
                    if (!captured && isBackDrag(delta.x, delta.y, slop)) {
                        captured = true
                        if (!closeKeyboard) {
                            if (isOverlay) dragging = true
                            else dispatcher?.dispatchOnBackStarted(
                                BackEventCompat(start.x, start.y, 0f, BackEventCompat.EDGE_LEFT),
                            )
                        }
                    }
                    if (captured) {
                        change.consume()
                        if (!closeKeyboard) {
                            val amount = (delta.x / size.width).coerceIn(0f, .95f)
                            if (isOverlay) progress = amount
                            else dispatcher?.dispatchOnBackProgressed(
                                BackEventCompat(change.position.x, change.position.y, amount, BackEventCompat.EDGE_LEFT),
                            )
                        }
                    }
                }
            } finally {
                if (captured && !closeKeyboard) {
                    if (isOverlay) {
                        dragging = false
                        settleRequest++
                    } else if (!committed) dispatcher?.dispatchOnBackCancelled()
                }
            }
        }
    }
    Box(modifier.fillMaxSize().then(gestures)) {
        if (isOverlay) {
            Box(Modifier.fillMaxSize().clipToBounds()) {
                Box(Modifier.fillMaxSize().graphicsLayer { translationX = progress * size.width }) { content() }
            }
        } else content()
    }
}

@Composable
internal fun SwipeBackDialogContent(onDismiss: () -> Unit, content: @Composable () -> Unit) {
    val window = (LocalView.current.parent as? DialogWindowProvider)?.window
    SideEffect { window?.setDimAmount(0f) }
    SwipeBackHost(overlayDismiss = onDismiss, content = content)
}
