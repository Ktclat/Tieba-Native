@file:OptIn(androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class)

package com.huanchengfly.tieba.post.ui.page.thread

import androidx.compose.animation.core.animate
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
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
import androidx.compose.ui.unit.dp
import androidx.datastore.preferences.core.booleanPreferencesKey
import com.huanchengfly.tieba.post.R
import kotlin.math.abs

internal val ThreadAuthorSwipeKey = booleanPreferencesKey("threadAuthorSwipe")

/** The post moves with the finger, then the navigation transition brings the profile in from the right. */
@Composable
internal fun ThreadAuthorSwipeArea(
    authorId: Long?,
    onOpen: (Long) -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit,
) {
    if (authorId == null) {
        Box(modifier, content = content)
        return
    }

    var progress by remember(authorId) { mutableFloatStateOf(0f) }
    var dragging by remember(authorId) { mutableStateOf(false) }
    val showAffordance by remember(authorId) { derivedStateOf { progress > 0f } }
    val open by rememberUpdatedState(onOpen)
    val motion = MaterialTheme.motionScheme.fastSpatialSpec<Float>()
    LaunchedEffect(authorId, dragging) {
        if (!dragging && progress > 0f) {
            animate(progress, 0f, animationSpec = motion) { value, _ -> progress = value.coerceIn(0f, 1f) }
        }
    }

    Box(modifier.clipToBounds().pointerInput(authorId) {
        val systemEdge = 24.dp.toPx()
        val threshold = 64.dp.toPx()
        val slop = viewConfiguration.touchSlop
        awaitEachGesture {
            val down = awaitFirstDown(requireUnconsumed = false)
            if (down.position.x !in (size.width * .55f)..(size.width - systemEdge)) return@awaitEachGesture
            var captured = false
            try {
                while (true) {
                    val change = awaitPointerEvent().changes.singleOrNull()?.takeIf { it.id == down.id } ?: break
                    if (change.isConsumed) break
                    val leftward = down.position.x - change.position.x
                    val vertical = abs(change.position.y - down.position.y)
                    if (!captured && (leftward < -slop || vertical > slop && vertical >= leftward)) break
                    if (!change.pressed) {
                        if (captured && leftward >= threshold && leftward >= vertical * 1.25f) {
                            change.consume()
                            open(authorId)
                        }
                        break
                    }
                    if (!captured && leftward > slop && leftward > vertical * 1.25f) {
                        captured = true
                        dragging = true
                    }
                    if (captured) {
                        progress = (leftward / threshold).coerceIn(0f, 1f)
                        change.consume()
                    }
                }
            } finally {
                if (captured) dragging = false
            }
        }
    }) {
        Box(Modifier.fillMaxSize().graphicsLayer { translationX = -progress * 32.dp.toPx() }, content = content)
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
