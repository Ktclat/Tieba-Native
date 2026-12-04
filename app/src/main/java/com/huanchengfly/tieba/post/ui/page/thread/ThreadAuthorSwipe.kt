@file:OptIn(androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class)

package com.huanchengfly.tieba.post.ui.page.thread

import androidx.compose.animation.core.animate
import androidx.activity.BackEventCompat
import androidx.activity.OnBackPressedDispatcher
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
import kotlinx.coroutines.delay
import androidx.compose.ui.AbsoluteAlignment
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.res.vectorResource
import androidx.compose.ui.semantics.clearAndSetSemantics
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
    onOpen: (Long, Float) -> Unit,
    modifier: Modifier = Modifier,
    onBack: (() -> Unit)? = null,
    confirmBack: Boolean = false,
    backDispatcher: OnBackPressedDispatcher? = null,
    foreground: Boolean = true,
    authorPreview: (@Composable BoxScope.() -> Unit)? = null,
    content: @Composable BoxScope.() -> Unit,
) {
    if (authorId == null && onBack == null) {
        Box(modifier, content = content)
        return
    }

    var progress by remember { mutableFloatStateOf(0f) }
    var openingAuthor by remember { mutableStateOf(false) }
    var backOffset by remember { mutableFloatStateOf(0f) }
    var dragging by remember { mutableStateOf(false) }
    val coordinates = remember { SwipeCoordinates() }
    val dispatcher = backDispatcher.takeUnless { confirmBack }
    val showAuthor by remember { derivedStateOf { progress > 0f } }
    val open by rememberUpdatedState(onOpen)
    val back by rememberUpdatedState(onBack)
    val needsConfirmation by rememberUpdatedState(confirmBack)
    val density = LocalDensity.current
    val layoutDirection = LocalLayoutDirection.current
    val systemGestures = WindowInsets.systemGestures
    val leftInset = maxOf(with(density) { 24.dp.toPx() }, systemGestures.getLeft(density, layoutDirection).toFloat())
    val rightInset = maxOf(with(density) { 24.dp.toPx() }, systemGestures.getRight(density, layoutDirection).toFloat())
    val motion = MaterialTheme.motionScheme.fastSpatialSpec<Float>()
    LaunchedEffect(foreground) {
        if (foreground) {
            progress = 0f
            openingAuthor = false
        }
    }
    LaunchedEffect(openingAuthor, foreground) {
        if (openingAuthor && foreground) {
            // Recover the post if the navigator could not open the destination.
            delay(350)
            openingAuthor = false
        }
    }
    LaunchedEffect(dragging, openingAuthor) {
        if (dragging || openingAuthor) return@LaunchedEffect
        if (progress > 0f) animate(progress, 0f, animationSpec = motion) { value, _ ->
            progress = value.coerceIn(0f, 1f)
        }
        if (backOffset > 0f) animate(backOffset, 0f, animationSpec = motion) { value, _ ->
            backOffset = value.coerceAtLeast(0f)
        }
    }

    val gestures = Modifier.clipToBounds()
        .onGloballyPositioned { coordinates.value = it }
        .pointerInput(authorId, onBack != null, dispatcher, foreground, authorPreview != null, leftInset, rightInset) {
            val authorThreshold = 64.dp.toPx()
            val backThreshold = 88.dp.toPx()
            val slop = viewConfiguration.touchSlop
            awaitEachGesture {
                val down = awaitFirstDown(requireUnconsumed = false)
                if (!foreground || openingAuthor) return@awaitEachGesture
                val start = down.position.x
                val fromLeft = back != null && start in leftInset..(size.width * .45f)
                val fromRight = authorId != null && start in (size.width * .55f)..(size.width - rightInset)
                if (!fromLeft && !fromRight) return@awaitEachGesture
                val threshold = if (fromLeft) backThreshold else authorThreshold
                val downInRoot = coordinates.inRoot(down.position)
                // Dispatch to the same NavHost used by Android's back gesture so its previous
                // entry is already composed and seeking when the drag reveals it.
                val predictive = dispatcher?.takeIf { fromLeft && it.hasEnabledCallbacks() }
                var captured = false
                var committed = false
                try {
                    while (true) {
                        val change = awaitPointerEvent().changes.singleOrNull()?.takeIf { it.id == down.id } ?: break
                        if (change.isConsumed) break
                        val location = coordinates.inRoot(change.position)
                        val delta = (location.x - downInRoot.x) * if (fromLeft) 1f else -1f
                        val vertical = abs(location.y - downInRoot.y)
                        if (!captured && (delta < -slop || vertical > slop && vertical >= delta)) break
                        if (!change.pressed) {
                            if (captured && delta >= threshold && delta >= vertical * 1.25f) {
                                change.consume()
                                committed = true
                                when {
                                    predictive != null -> predictive.onBackPressed()
                                    fromLeft -> back?.invoke()
                                    authorId != null -> {
                                        openingAuthor = authorPreview != null
                                        open(authorId, progress.takeIf { openingAuthor } ?: 0f)
                                    }
                                }
                            }
                            break
                        }
                        if (!captured && delta > slop && delta > vertical * 1.25f) {
                            captured = true
                            dragging = true
                            predictive?.dispatchOnBackStarted(BackEventCompat(
                                downInRoot.x, downInRoot.y, 0f, BackEventCompat.EDGE_LEFT,
                            ))
                        }
                        if (captured) {
                            when {
                                predictive != null -> predictive.dispatchOnBackProgressed(BackEventCompat(
                                    location.x, location.y, (delta / size.width).coerceIn(0f, .95f),
                                    BackEventCompat.EDGE_LEFT,
                                ))
                                fromLeft && !needsConfirmation -> backOffset = delta.coerceIn(0f, size.width * .25f)
                                fromLeft -> Unit
                                authorPreview != null -> progress = (delta / size.width).coerceIn(0f, .9f)
                                else -> progress = (delta / threshold).coerceIn(0f, 1f)
                            }
                            change.consume()
                        }
                    }
                } finally {
                    if (captured) {
                        if (!committed) predictive?.dispatchOnBackCancelled()
                        dragging = false
                    }
                }
            }
        }
    Box(modifier.then(gestures)) {
        Box(Modifier.fillMaxSize().graphicsLayer {
            translationX = backOffset - progress * if (authorPreview != null) size.width else 32.dp.toPx()
        }, content = content)
        if (showAuthor && authorPreview != null) {
            Box(Modifier.matchParentSize().clearAndSetSemantics {}.graphicsLayer {
                translationX = size.width * (1f - progress)
            }, content = authorPreview)
        } else if (showAuthor) {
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

private class SwipeCoordinates {
    var value: LayoutCoordinates? = null

    fun inRoot(position: Offset): Offset =
        value?.takeIf { it.isAttached }?.localToRoot(position) ?: position
}
