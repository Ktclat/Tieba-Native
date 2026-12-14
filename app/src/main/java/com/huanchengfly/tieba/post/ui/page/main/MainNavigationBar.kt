package com.huanchengfly.tieba.post.ui.page.main

import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.mandatorySystemGestures
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FloatingToolbarDefaults
import androidx.compose.material3.HorizontalFloatingToolbar
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ShortNavigationBar
import androidx.compose.material3.ShortNavigationBarItem
import androidx.compose.material3.ShortNavigationBarItemDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.constrainHeight
import androidx.compose.ui.unit.dp
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.compose.ui.util.lerp
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.collections.immutable.ImmutableList

internal val HideNavigationOnScrollKey = booleanPreferencesKey("hideNavigationOnScroll")
internal val FloatingNavigationBarKey = booleanPreferencesKey("floatingNavigationBar")
internal val LocalFloatingFeedClearance = staticCompositionLocalOf { 0.dp }

@Stable
internal class MainNavigationScrollState(private val scrollRangePx: Float) : NestedScrollConnection {
    var hiddenFraction by mutableFloatStateOf(0f)
        private set
    private var moving by mutableStateOf(false)
    private var pointerDown = false
    private var flinging = false
    // Scaffold measures the bar before its body. This is the bar alone, without system insets.
    var measuredBarHeightPx = 0
    val visibleBarHeightPx: Int get() = (measuredBarHeightPx * (1f - hiddenFraction)).roundToInt()
    val bufferedHeightPx: Int get() =
        if (moving && hiddenFraction > 0f && hiddenFraction < 1f) visibleBarHeightPx else 0

    fun reveal() {
        hiddenFraction = 0f
        moving = false
    }

    fun pointerPressed(pressed: Boolean) {
        pointerDown = pressed
        if (!pressed && !flinging) moving = false
    }

    override fun onPostScroll(consumed: Offset, available: Offset, source: NestedScrollSource): Offset {
        val next = updateNavigationHideFraction(hiddenFraction, consumed.y, scrollRangePx)
        if (next != hiddenFraction) {
            moving = (pointerDown || flinging) && available.y == 0f
            hiddenFraction = next
        } else if (available.y != 0f) {
            // A list at its edge must be able to reach its final row even before the finger lifts.
            moving = false
        }
        return Offset.Zero
    }

    override suspend fun onPreFling(available: Velocity): Velocity {
        flinging = true
        return Velocity.Zero
    }

    override suspend fun onPostFling(consumed: Velocity, available: Velocity): Velocity {
        flinging = false
        if (!pointerDown) moving = false
        return Velocity.Zero
    }
}

/** Observe physical contact without consuming taps, drags, or flings from the active page. */
internal fun Modifier.observeNavigationTouch(state: MainNavigationScrollState) = pointerInput(state) {
    awaitEachGesture {
        awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
        state.pointerPressed(true)
        try {
            do {
                val pressed = awaitPointerEvent(PointerEventPass.Initial).changes.any { it.pressed }
            } while (pressed)
        } finally {
            state.pointerPressed(false)
        }
    }
}

/** During a drag, measure the page once up to the system inset and clip it at the moving bar. */
internal fun Modifier.mainTabViewport(padding: PaddingValues, state: MainNavigationScrollState): Modifier =
    padding(padding).clipToBounds().layout { measurable, constraints ->
        val extra = if (constraints.hasBoundedHeight) state.bufferedHeightPx else 0
        val page = measurable.measure(constraints.copy(
            minHeight = constraints.minHeight + extra,
            maxHeight = constraints.maxHeight + extra,
        ))
        layout(page.width, constraints.constrainHeight(page.height)) { page.placeRelative(0, 0) }
    }

@Composable
internal fun MainNavigationBarSlot(
    state: MainNavigationScrollState,
    navigationInsets: WindowInsets = WindowInsets.navigationBars.union(
        WindowInsets.mandatorySystemGestures.only(WindowInsetsSides.Bottom),
    ),
    content: @Composable () -> Unit,
) {
    val show by remember(state) { derivedStateOf { state.hiddenFraction < 1f } }
    Layout(
        modifier = Modifier.fillMaxWidth()
            .windowInsetsPadding(navigationInsets.only(WindowInsetsSides.Horizontal + WindowInsetsSides.Bottom))
            .clipToBounds(),
        content = { if (show) Box { content() } },
    ) { children, constraints ->
        val bar = children.firstOrNull()?.measure(constraints.copy(minHeight = 0))
        if (bar != null) state.measuredBarHeightPx = bar.height
        layout(constraints.maxWidth, state.visibleBarHeightPx) { bar?.placeRelative(0, 0) }
    }
}

/**
 * Wait for a hold on any item, or accept a deliberate horizontal swipe on the active item.
 * The platform item still owns short taps. Once dragging, keep receiving the same pointer even
 * when it moves across another item, and consume its release so it cannot also click.
 */
private fun Modifier.scrubFloatingNavigation(
    itemIndex: Int,
    itemCount: Int,
    rtl: Boolean,
    selectedIndex: () -> Int,
    onStart: (Float, Boolean) -> Unit,
    onMove: (Float) -> Unit,
    onFinish: (Float, Boolean) -> Unit,
) = pointerInput(itemIndex, itemCount, rtl) {
    awaitEachGesture {
        val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
        var initialDelta = 0f
        val beforeHold = withTimeoutOrNull(viewConfiguration.longPressTimeoutMillis) {
            var change = awaitPointerEvent(PointerEventPass.Initial).changes.firstOrNull { it.id == down.id }
            while (change != null && change.pressed && !change.isConsumed &&
                (change.position - down.position).getDistance() < viewConfiguration.touchSlop
            ) {
                change = awaitPointerEvent(PointerEventPass.Initial).changes.firstOrNull { it.id == down.id }
            }
            if (change == null || !change.pressed || change.isConsumed) {
                false
            } else {
                val delta = change.position - down.position
                initialDelta = delta.x
                itemIndex == selectedIndex() && abs(delta.x) > abs(delta.y)
            }
        }
        if (beforeHold == false) return@awaitEachGesture

        val itemWidth = size.width.coerceAtLeast(1).toFloat()
        val direction = if (rtl) -1f else 1f
        var displacement = initialDelta
        fun position() = (itemIndex + direction * displacement / itemWidth)
            .coerceIn(0f, (itemCount - 1).toFloat())
        onStart(position(), beforeHold == null)
        var released = false
        try {
            while (true) {
                val change = awaitPointerEvent(PointerEventPass.Initial).changes.firstOrNull { it.id == down.id }
                    ?: break
                if (change.isConsumed) break
                if (!change.pressed) {
                    change.consume()
                    released = true
                    break
                }
                displacement += change.positionChange().x
                change.consume()
                onMove(position())
            }
        } finally {
            onFinish(position(), released)
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun MainNavigationBar(
    currentPosition: Int,
    onSelect: (Int) -> Unit,
    navigationItems: ImmutableList<NavigationItem>,
    modifier: Modifier = Modifier,
    floating: Boolean = false,
) {
    val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    val select by rememberUpdatedState(onSelect)
    val current by rememberUpdatedState(currentPosition)
    val haptics = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    val motion = MaterialTheme.motionScheme.fastSpatialSpec<Float>()
    val indicatorColor = MaterialTheme.colorScheme.secondaryContainer
    var scrubPosition by remember(navigationItems.size, floating) { mutableStateOf<Float?>(null) }
    var settling by remember { mutableStateOf<Job?>(null) }
    val previewIndex by remember(navigationItems.size, floating) {
        derivedStateOf { scrubPosition?.roundToInt() }
    }
    val showMovingIndicator by remember(navigationItems.size, floating) {
        derivedStateOf { scrubPosition != null }
    }
    val centers = remember(navigationItems.size) { mutableStateMapOf<Int, Offset>() }
    var barOrigin by remember { mutableStateOf(Offset.Zero) }
    val destinations: @Composable () -> Unit = {
        navigationItems.forEachIndexed { index, item ->
            key(item.id) {
                val selected = index == (previewIndex ?: currentPosition)
                val drag = if (floating && navigationItems.size > 1) {
                    Modifier.onGloballyPositioned { coordinates ->
                        centers[index] = coordinates.positionInRoot() +
                            Offset(coordinates.size.width / 2f, coordinates.size.height / 2f)
                    }.scrubFloatingNavigation(
                        itemIndex = index,
                        itemCount = navigationItems.size,
                        rtl = rtl,
                        selectedIndex = { current },
                        onStart = { position, longPress ->
                            settling?.cancel()
                            scrubPosition = position
                            if (longPress) haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                        },
                        onMove = { scrubPosition = it },
                        onFinish = { position, released ->
                            val target = if (released) position.roundToInt() else current
                            if (released && target != current) select(target)
                            settling = scope.launch {
                                Animatable(position).animateTo(target.toFloat(), motion) { scrubPosition = value }
                                scrubPosition = null
                            }
                        },
                    )
                } else if (selected && navigationItems.size > 1) {
                    Modifier.pointerInput(index, navigationItems.size, rtl) {
                        var distance = 0f
                        detectHorizontalDragGestures(
                            onDragStart = { distance = 0f },
                            onHorizontalDrag = { change, delta ->
                                change.consume()
                                distance += if (rtl) -delta else delta
                            },
                            onDragEnd = {
                                val target = resolveNavigationDragTarget(index, distance, size.width.toFloat(), navigationItems.size)
                                if (target != index) select(target)
                            },
                        )
                    }
                } else Modifier
                ShortNavigationBarItem(
                    selected = selected,
                    onClick = {
                        settling?.cancel()
                        scrubPosition = null
                        select(index)
                    },
                    modifier = drag.destinationBadgeDescription(item),
                    colors = if (!showMovingIndicator) ShortNavigationBarItemDefaults.colors()
                    else ShortNavigationBarItemDefaults.colors(selectedIndicatorColor = Color.Transparent),
                    label = null,
                    // The item sizes its animated indicator and ripple around this slot.
                    icon = {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(2.dp),
                        ) {
                            DestinationIcon(item, selected)
                            Text(
                                item.title(selected),
                                style = MaterialTheme.typography.labelMedium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    },
                )
            }
        }
    }
    val noInsets = WindowInsets(0, 0, 0, 0) // MainNavigationBarSlot owns the system insets.
    if (floating) {
        val margin = FloatingToolbarDefaults.ScreenOffset
        Box(
            Modifier.fillMaxWidth().padding(start = margin, end = margin, top = 8.dp, bottom = margin),
            contentAlignment = Alignment.Center,
        ) {
            HorizontalFloatingToolbar(
                expanded = true,
                modifier = modifier.width((80 * navigationItems.size).dp),
                contentPadding = PaddingValues(horizontal = 8.dp),
            ) {
                ShortNavigationBar(
                    modifier = Modifier.wrapContentWidth()
                        .onGloballyPositioned { barOrigin = it.positionInRoot() }
                        .drawBehind {
                            val position = scrubPosition ?: return@drawBehind
                            val leftIndex = position.toInt()
                            val left = centers[leftIndex] ?: return@drawBehind
                            val right = centers[leftIndex + 1] ?: left
                            val centerX = lerp(left.x, right.x, position - leftIndex) - barOrigin.x
                            val centerY = left.y - barOrigin.y
                            val width = 60.dp.toPx()
                            val height = 46.dp.toPx().coerceAtMost(size.height)
                            drawRoundRect(
                                color = indicatorColor,
                                topLeft = Offset(centerX - width / 2, centerY - height / 2),
                                size = Size(width, height),
                                cornerRadius = CornerRadius(height / 2),
                            )
                        },
                    containerColor = Color.Transparent,
                    windowInsets = noInsets,
                    content = destinations,
                )
            }
        }
    } else {
        ShortNavigationBar(
            modifier = modifier.wrapContentWidth(),
            windowInsets = noInsets,
            content = destinations,
        )
    }
}
