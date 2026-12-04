@file:OptIn(androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class)

package com.huanchengfly.tieba.post.ui.page.thread

import androidx.compose.animation.core.animate
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.systemGestures
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.AbsoluteAlignment
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.res.vectorResource
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.dp
import androidx.datastore.preferences.core.booleanPreferencesKey
import com.huanchengfly.tieba.post.R
import kotlin.math.abs

internal val ThreadAuthorSwipeKey = booleanPreferencesKey("threadAuthorSwipe")

/**
 * Keep the outside edges for system navigation and let scrollable children handle drags first.
 * A rightward drag translates the post, while a leftward drag reveals the author action.
 */
@Composable
internal fun ThreadAuthorSwipeArea(
    authorId: Long?,
    onOpen: (Long) -> Unit,
    modifier: Modifier = Modifier,
    onBack: (() -> Unit)? = null,
    confirmBack: Boolean = false,
    content: @Composable BoxScope.() -> Unit,
) {
    if (authorId == null && onBack == null) {
        Box(modifier, content = content)
        return
    }

    var progress by remember { mutableFloatStateOf(0f) }
    var backOffset by remember { mutableFloatStateOf(0f) }
    var dragging by remember { mutableStateOf(false) }
    var exitWidth by remember { mutableFloatStateOf(0f) }
    val showAffordance by remember { derivedStateOf { progress > 0f } }
    val open by rememberUpdatedState(onOpen)
    val back by rememberUpdatedState(onBack)
    val confirm by rememberUpdatedState(confirmBack)
    val density = LocalDensity.current
    val layoutDirection = LocalLayoutDirection.current
    val systemGestures = WindowInsets.systemGestures
    val leftInset = maxOf(with(density) { 24.dp.toPx() }, systemGestures.getLeft(density, layoutDirection).toFloat())
    val rightInset = maxOf(with(density) { 24.dp.toPx() }, systemGestures.getRight(density, layoutDirection).toFloat())
    val motion = MaterialTheme.motionScheme.fastSpatialSpec<Float>()
    LaunchedEffect(dragging, exitWidth) {
        if (dragging) return@LaunchedEffect
        if (exitWidth > 0f) {
            if (!confirm) {
                animate(backOffset, exitWidth, animationSpec = tween(140)) { value, _ -> backOffset = value }
                back?.invoke()
                return@LaunchedEffect
            }
            back?.invoke()
            exitWidth = 0f
            return@LaunchedEffect
        }
        if (progress > 0f) animate(progress, 0f, animationSpec = motion) { value, _ ->
            progress = value.coerceIn(0f, 1f)
        }
        if (backOffset > 0f) animate(backOffset, 0f, animationSpec = motion) { value, _ ->
            backOffset = value.coerceAtLeast(0f)
        }
    }

    Box(modifier.clipToBounds().pointerInput(authorId, onBack != null, leftInset, rightInset) {
        val authorThreshold = 64.dp.toPx()
        val backThreshold = 88.dp.toPx()
        val slop = viewConfiguration.touchSlop
        awaitEachGesture {
            val down = awaitFirstDown(requireUnconsumed = false)
            if (exitWidth > 0f) return@awaitEachGesture
            val start = down.position.x
            val fromLeft = back != null && start in leftInset..(size.width * .45f)
            val fromRight = authorId != null && start in (size.width * .55f)..(size.width - rightInset)
            if (!fromLeft && !fromRight) return@awaitEachGesture
            val threshold = if (fromLeft) backThreshold else authorThreshold
            var captured = false
            try {
                while (true) {
                    val change = awaitPointerEvent().changes.singleOrNull()?.takeIf { it.id == down.id } ?: break
                    if (change.isConsumed) break
                    val delta = if (fromLeft) change.position.x - start else start - change.position.x
                    val vertical = abs(change.position.y - down.position.y)
                    if (!captured && (delta < -slop || vertical > slop && vertical >= delta)) break
                    if (!change.pressed) {
                        if (captured && delta >= threshold && delta >= vertical * 1.25f) {
                            change.consume()
                            if (fromLeft) exitWidth = size.width.toFloat()
                            else if (authorId != null) open(authorId)
                        }
                        break
                    }
                    if (!captured && delta > slop && delta > vertical * 1.25f) {
                        captured = true
                        dragging = true
                    }
                    if (captured) {
                        if (fromLeft) backOffset = delta.coerceAtLeast(0f)
                        else progress = (delta / threshold).coerceIn(0f, 1f)
                        change.consume()
                    }
                }
            } finally {
                if (captured) dragging = false
            }
        }
    }) {
        Box(Modifier.fillMaxSize().graphicsLayer {
            translationX = backOffset - progress * 32.dp.toPx()
        }, content = content)
        if (showAffordance) {
            Box(
                modifier = Modifier.align(AbsoluteAlignment.CenterRight).size(40.dp).graphicsLayer {
                    translationX = (1f - progress) * size.width
                    alpha = progress
                }.background(MaterialTheme.colorScheme.secondaryContainer, CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    ImageVector.vectorResource(R.drawable.ms_person),
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSecondaryContainer,
                    modifier = Modifier.size(20.dp),
                )
            }
        }
    }
}
