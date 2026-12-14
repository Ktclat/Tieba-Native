@file:OptIn(androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class)

package com.huanchengfly.tieba.post.ui.page.main

import kotlinx.coroutines.runBlocking
import android.app.Application
import android.graphics.BitmapFactory
import android.graphics.Rect
import android.view.View
import androidx.activity.OnBackPressedDispatcher
import androidx.activity.compose.BackHandler
import androidx.activity.compose.LocalOnBackPressedDispatcherOwner
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MaterialExpressiveTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import com.huanchengfly.tieba.post.ui.page.LocalNavigator
import com.huanchengfly.tieba.post.ui.common.windowsizeclass.WindowWidthSizeClass
import com.huanchengfly.tieba.post.ui.utils.DevicePosture
import com.huanchengfly.tieba.post.ui.utils.MainNavigationContentPosition
import com.ramcosta.composedestinations.navigation.EmptyDestinationsNavigator
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.height
import androidx.compose.ui.unit.width
import com.huanchengfly.tieba.post.R
import com.huanchengfly.tieba.post.ui.captureReviewImage
import com.huanchengfly.tieba.post.ui.widgets.compose.LazyLoad
import com.huanchengfly.tieba.post.ui.widgets.compose.MyScaffold
import kotlinx.collections.immutable.toImmutableList
import java.io.File
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.compose.LocalLifecycleOwner
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [28], application = Application::class, qualifiers = "zh-rCN-w360dp-h720dp-mdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class MainNavigationBarTest {
    @get:Rule val compose = createComposeRule()
    private lateinit var view: View
    private val pageAtActivation = mutableListOf<Int>()
    private val measures = mutableMapOf<Int, Int>()
    private val compositions = mutableListOf<Int>()
    private val disposals = mutableListOf<Int>()
    private val requests = mutableListOf<Int>()
    private val backTargets = mutableListOf<Int>()
    private val pageFocus = mutableMapOf<Int, Boolean>()
    private val focusRequests = mutableMapOf<Int, FocusRequester>()
    private lateinit var tabSelection: MainTabSelection
    private val tabLifecycles = mutableMapOf<Int, LifecycleOwner>()
    private lateinit var backDispatcher: OnBackPressedDispatcher
    private val measuredAtActivation = mutableListOf<Boolean>()
    private lateinit var navScroll: MainNavigationScrollState
    private val hideFraction: Float get() = navScroll.hiddenFraction
    private var bottomBarCompositions = 0
    private var originalViewportMeasures = 0
    private val refreshedPages = mutableListOf<Int>()
    private val titles = listOf("首页", "动态", "消息", "我")
    private val icons = listOf(
        R.drawable.ms_home to R.drawable.ms_home_filled,
        R.drawable.ms_explore to R.drawable.ms_explore_filled,
        R.drawable.ms_notifications to R.drawable.ms_notifications_filled,
        R.drawable.ms_person to R.drawable.ms_person_filled,
    )
    private val floatingBackdrop = Color(0xFFE5EAD9)
    private val rowLabels = listOf("帖子", "动态", "消息", "收藏")

    @OptIn(ExperimentalFoundationApi::class)
    private fun show(
        layoutDirection: LayoutDirection = LayoutDirection.Ltr,
        compareOriginalViewport: Boolean = false,
        floating: Boolean = false,
        hideOnScroll: Boolean = true,
    ) {
        compose.setContent {
            val currentView = LocalView.current
            SideEffect { view = currentView }
            val distance = with(LocalDensity.current) { 132.dp.toPx() }
            val selection = rememberMainTabSelection("0")
            val scroll = remember(selection.id, distance) { MainNavigationScrollState(distance) }
            SideEffect {
                tabSelection = selection
                navScroll = scroll
            }
            backDispatcher = checkNotNull(LocalOnBackPressedDispatcherOwner.current).onBackPressedDispatcher
            val items = remember {
                listOf(
                    R.string.title_main, R.string.title_explore, R.string.title_notifications, R.string.title_user,
                ).mapIndexed { index, title ->
                    NavigationItem(
                        id = index.toString(),
                        icon = icons[index].first,
                        selectedIcon = icons[index].second,
                        title = { stringResource(title) },
                        badge = index == 2,
                        badgeText = if (index == 2) "217" else null,
                        onClick = {
                            pageAtActivation += selection.id.toInt()
                            measuredAtActivation += index in measures
                        },
                        content = { FeedPage(index) },
                    )
                }.toImmutableList()
            }
            CompositionLocalProvider(LocalLayoutDirection provides layoutDirection) {
                MaterialExpressiveTheme {
                    MyScaffold(
                        modifier = Modifier.fillMaxSize()
                            .then(if (hideOnScroll) Modifier.nestedScroll(scroll).observeNavigationTouch(scroll) else Modifier)
                            .testTag("window"),
                        backgroundColor = if (floating) floatingBackdrop else MaterialTheme.colorScheme.surface,
                        bottomBar = {
                            SideEffect { bottomBarCompositions++ }
                            MainNavigationBarSlot(
                                state = scroll,
                                navigationInsets = WindowInsets(bottom = 24.dp),
                            ) {
                                MainNavigationBar(
                                    currentPosition = selection.id.toInt(),
                                    onSelect = { index -> selection.activate(items[index]) { refreshedPages += index } },
                                    navigationItems = items,
                                    modifier = Modifier.testTag("navigation-bar"),
                                    floating = floating,
                                )
                            }
                        },
                    ) { padding ->
                        Box(Modifier.fillMaxSize()) {
                            if (compareOriginalViewport) {
                                // Before the change, every distinct Scaffold bottom inset constrained the page.
                                Column(Modifier.fillMaxSize().padding(padding).clearAndSetSemantics { }
                                    .drawWithContent { }.layout { child, constraints ->
                                        originalViewportMeasures++
                                        val page = child.measure(constraints)
                                        layout(page.width, page.height) { page.place(0, 0) }
                                    }) {
                                    FeedRows(selection.id.toInt(), tag = "original-feed")
                                }
                            }
                            MainTabHost(
                                selectedId = selection.id,
                                navigationItems = items,
                                modifier = Modifier.fillMaxSize().mainTabViewport(padding, scroll),
                            )
                        }
                    }
                }
            }
        }
    }

    @Composable
    private fun FeedPage(index: Int) {
        val owner = LocalLifecycleOwner.current
        val requester = remember { FocusRequester() }
        DisposableEffect(index) {
            focusRequests[index] = requester
            compositions += index
            tabLifecycles[index] = owner
            onDispose { disposals += index }
        }
        var loaded by remember { mutableStateOf(false) }
        LazyLoad(loaded) {
            requests += index
            loaded = true
        }
        BackHandler { backTargets += index }
        Column(Modifier.fillMaxSize().layout { measurable, constraints ->
            measures[index] = measures.getOrDefault(index, 0) + 1
            val child = measurable.measure(constraints)
            layout(child.width, child.height) { child.place(0, 0) }
        }
            .testTag("page-$index").focusRequester(requester)
            .onFocusChanged { pageFocus[index] = it.isFocused }.focusable()) {
            FeedRows(index, tag = "feed")
        }
    }

    @Composable
    private fun FeedRows(index: Int, tag: String) {
        Text(titles[index], Modifier.padding(16.dp), style = MaterialTheme.typography.headlineMedium)
        HorizontalDivider()
        LazyColumn(Modifier.fillMaxSize().testTag(tag)) {
            items(50) { row ->
                Column(Modifier.fillMaxWidth().padding(16.dp)) {
                    Text("${rowLabels[index]} ${row + 1}", style = MaterialTheme.typography.titleMedium)
                    Text("贴吧讨论", color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                HorizontalDivider()
            }
        }
    }

    private fun dragFeed(deltaY: Float) {
        compose.onNodeWithTag("feed").performTouchInput {
            down(center)
            moveBy(Offset(0f, deltaY), delayMillis = 100)
            advanceEventTime(400)
            up()
        }
        compose.waitForIdle()
    }

    @Test fun scrollTranslatesTheWholeNavigationBarAndRevealsIt() {
        show()
        val window = compose.onNodeWithTag("window").getUnclippedBoundsInRoot()
        val feed = compose.onNodeWithTag("feed")
        val bar = compose.onNodeWithTag("navigation-bar")
        val visible = bar.getUnclippedBoundsInRoot()
        assertTrue(visible.height >= 48.dp)
        assertEquals(window.width, visible.width)
        assertEquals(window.bottom - 24.dp - visible.height, feed.getUnclippedBoundsInRoot().bottom)
        compose.captureReviewImage(view, "nav-visible.png")
        assertIndicatorSurroundsIconAndLabel("nav-visible.png")

        dragFeed(-82f)
        val partial = compose.runOnIdle { hideFraction }
        assertEquals("Expected half hide", 0.5f, partial, 0.01f)
        val translated = bar.getUnclippedBoundsInRoot()
        val safeBottom = window.bottom - 24.dp
        assertEquals(visible.height, translated.height)
        assertEquals(visible.width, translated.width)
        assertEquals(visible.left, translated.left)
        assertEquals(visible.top.value + visible.height.value * partial, translated.top.value, 1f)
        assertTrue(translated.bottom > safeBottom)
        val visiblePixels = bar.fetchSemanticsNode().boundsInRoot
        assertEquals(safeBottom.value, visiblePixels.bottom, 1f)
        compose.captureReviewImage(view, "nav-partial.png")
        // The same point in the visible surface retains its color while moving.
        val sampleX = visible.left.value.toInt() + 40
        assertEquals(
            screenshotPixel("nav-visible.png", sampleX, visible.top.value.toInt() + 12),
            screenshotPixel("nav-partial.png", sampleX, translated.top.value.toInt() + 12),
        )

        dragFeed(-220f)
        compose.runOnIdle { assertEquals(1f, hideFraction) }
        assertEquals(window.bottom - 24.dp, feed.getUnclippedBoundsInRoot().bottom)
        bar.assertDoesNotExist()
        compose.onAllNodes(hasClickAction() and hasText(titles[0])).assertCountEquals(0)
        compose.captureReviewImage(view, "nav-hidden.png")

        dragFeed(240f)
        compose.runOnIdle { assertEquals(0f, hideFraction) }
        assertEquals(visible, bar.getUnclippedBoundsInRoot())
        compose.captureReviewImage(view, "nav-revealed.png")
    }

    private fun scrollBy(dy: Float) {
        assertEquals(Offset.Zero, navScroll.onPostScroll(Offset(0f, dy), Offset.Zero, NestedScrollSource.UserInput))
    }

    @Test fun floatingBarKeepsDestinationsTappableAndLeavesRoomForTheFeedAndSystemBar() {
        show(floating = true)
        val window = compose.onNodeWithTag("window").getUnclippedBoundsInRoot()
        val bar = compose.onNodeWithTag("navigation-bar")
        val initial = bar.getUnclippedBoundsInRoot()
        val feed = compose.onNodeWithTag("feed")
        assertTrue(initial.left - window.left >= 16.dp)
        assertEquals(initial.left - window.left, window.right - initial.right)
        assertEquals(window.bottom - 24.dp - 16.dp, initial.bottom)
        assertTrue(initial.height in 48.dp..68.dp)
        assertTrue(feed.getUnclippedBoundsInRoot().bottom <= initial.top)
        val buttons = titles.map { title -> compose.onNode(hasText(title) and hasClickAction()) }
        val bounds = buttons.map { it.assertIsDisplayed().getUnclippedBoundsInRoot() }
        assertTrue(bounds.all { it.width >= 48.dp && it.height >= 48.dp && it.left >= initial.left && it.right <= initial.right })
        assertTrue(bounds.zipWithNext().all { (left, right) -> left.right <= right.left })
        compose.captureReviewImage(view, "nav-floating.png")
        assertIndicatorSurroundsIconAndLabel("nav-floating.png")
        val gapY = (initial.bottom + 8.dp).value.toInt()
        val gapX = ((initial.left + initial.right).value / 2f).toInt()
        assertEquals(floatingBackdrop.toArgb(), screenshotPixel("nav-floating.png", gapX, gapY))

        buttons[1].performTouchInput { click() }.assertIsSelected()
        buttons[1].performTouchInput { swipe(center, center + Offset(width * 1.2f, 0f), 400) }
        buttons[2].assertIsSelected().performClick()
        compose.onAllNodes(isSelected()).assertCountEquals(1)
        compose.runOnIdle { assertEquals(listOf(2), refreshedPages) }
        dragFeed(-82f)
        val partial = bar.getUnclippedBoundsInRoot()
        assertEquals(initial.width, partial.width)
        assertEquals(initial.height, partial.height)
        assertTrue(partial.top > initial.top)
        assertTrue(feed.fetchSemanticsNode().boundsInRoot.bottom <= partial.top.value)
        feed.performScrollToIndex(49)
        val lastPost = compose.onNodeWithText("${rowLabels[2]} 50").assertIsDisplayed().getUnclippedBoundsInRoot()
        assertTrue(lastPost.bottom <= bar.getUnclippedBoundsInRoot().top)
        feed.performScrollToIndex(0)
        dragFeed(-220f)
        bar.assertDoesNotExist()
        assertEquals(window.bottom - 24.dp, feed.getUnclippedBoundsInRoot().bottom)
        dragFeed(240f)
        assertEquals(initial, bar.getUnclippedBoundsInRoot())
    }

    @Test fun longPressFromAnotherItemPreviewsAndCommitsOnlyOnRelease() {
        show(floating = true)
        val source = compose.onNode(hasText(titles[1]) and hasClickAction())
        val destination = compose.onNode(hasText(titles[3]) and hasClickAction())
        val distance = destination.fetchSemanticsNode().boundsInRoot.center.x -
            source.fetchSemanticsNode().boundsInRoot.center.x
        source.performTouchInput {
            down(center)
            advanceEventTime(650L)
            moveTo(center + Offset(distance, 0f))
        }
        compose.runOnIdle { assertEquals("0", tabSelection.id) }
        destination.assertIsSelected()
        compose.captureReviewImage(view, "nav-floating-scrub.png")
        source.performTouchInput { up() }
        compose.runOnIdle { assertEquals("3", tabSelection.id) }
        destination.assertIsSelected()
    }

    @Test fun pinningTheBarKeepsItVisibleAcrossFeedScrolls() {
        show(floating = true, hideOnScroll = false)
        val bar = compose.onNodeWithTag("navigation-bar")
        val initial = bar.getUnclippedBoundsInRoot()
        dragFeed(-220f)
        bar.assertIsDisplayed()
        assertEquals(initial, bar.getUnclippedBoundsInRoot())
    }

    @Test fun dragChangesTheClipEveryFrameWithoutRemeasuringTheFeedEveryFrame() {
        show(compareOriginalViewport = true)
        val feed = compose.onNodeWithTag("feed")
        val bar = compose.onNodeWithTag("navigation-bar")
        val start = compose.runOnIdle { Triple(measures.getValue(0), originalViewportMeasures, bottomBarCompositions) }
        val visibleEdges = mutableListOf<Int>()
        feed.performTouchInput { down(center) }
        repeat(12) {
            compose.runOnIdle { scrollBy(-6f) }
            val top = bar.getUnclippedBoundsInRoot().top.value
            val clippedBottom = feed.fetchSemanticsNode().boundsInRoot.bottom
            assertEquals(top, clippedBottom, 1f)
            visibleEdges += clippedBottom.toInt()
        }
        compose.runOnIdle {
            val previousMeasures = originalViewportMeasures - start.second
            val activeMeasures = measures.getValue(0) - start.first
            println("12 navigation offsets: previous page measures=$previousMeasures, buffered page measures=$activeMeasures, bottom bar compositions=${bottomBarCompositions - start.third}")
            assertEquals(12, visibleEdges.distinct().size)
            assertTrue("The original viewport should remeasure at every offset", previousMeasures >= 12)
            assertTrue("Only the first partial offset should enlarge the page", activeMeasures <= 1)
            assertEquals("The bottom bar composable must not observe individual scroll pixels", start.third, bottomBarCompositions)
        }
        feed.performTouchInput { up() }
        // A partial stop commits the exact viewport, so the last item and accessibility bounds remain reachable.
        assertEquals(bar.getUnclippedBoundsInRoot().top, feed.getUnclippedBoundsInRoot().bottom)
        feed.performScrollToIndex(49)
        compose.onNodeWithText("帖子 50").assertIsDisplayed()
    }

    @Test fun flingUsesTheBufferedPageUntilTheListHitsAnEdgeOrFlingEnds() = runBlocking {
        val scroll = MainNavigationScrollState(100f)
        scroll.measuredBarHeightPx = 64
        scroll.onPreFling(androidx.compose.ui.unit.Velocity(0f, -500f))
        scroll.onPostScroll(Offset(0f, -25f), Offset.Zero, NestedScrollSource.SideEffect)
        assertEquals(48, scroll.bufferedHeightPx)
        scroll.onPostScroll(Offset.Zero, Offset(0f, -2f), NestedScrollSource.SideEffect)
        assertEquals(0, scroll.bufferedHeightPx)
        scroll.onPostScroll(Offset(0f, -25f), Offset.Zero, NestedScrollSource.SideEffect)
        assertEquals(32, scroll.bufferedHeightPx)
        scroll.onPostFling(androidx.compose.ui.unit.Velocity.Zero, androidx.compose.ui.unit.Velocity.Zero)
        assertEquals(0, scroll.bufferedHeightPx)
        assertEquals(0.5f, scroll.hiddenFraction)
    }

    private fun assertIndicatorSurroundsIconAndLabel(screenshot: String) {
        val selectedIcon = compose.onNodeWithTag("navigation-icon-0", useUnmergedTree = true)
        val selectedLabel = compose.onNode(hasText(titles[0]) and hasAnyAncestor(isSelectable()), useUnmergedTree = true)
        val inactiveLabel = compose.onNode(hasText(titles[1]) and hasAnyAncestor(isSelectable()), useUnmergedTree = true)
        // Sample just outside the glyphs, keeping antialiased icon and text pixels out of the check.
        fun backgroundBeside(node: SemanticsNodeInteraction): Int {
            val bounds = node.fetchSemanticsNode().boundsInRoot
            return screenshotPixel(screenshot, bounds.left.toInt() - 2, bounds.center.y.toInt())
        }
        val indicator = backgroundBeside(selectedIcon)
        assertNotEquals(backgroundBeside(inactiveLabel), indicator)
        assertEquals(indicator, backgroundBeside(selectedLabel))
    }

    private fun screenshotPixel(name: String, x: Int, y: Int): Int {
        val path = File("build/reports/ui-screenshots", name)
        val bitmap = BitmapFactory.decodeFile(path.absolutePath)
        return try {
            bitmap.getPixel(x, y)
        } finally {
            bitmap.recycle()
        }
    }

    @Test fun confirmedTapCommitsInTheInputEventAndDisplaysTheDestinationOnTheNextFrame() {
        show()
        val destination = compose.onNode(hasText(titles[3]) and hasClickAction())
        val viewport = compose.onNodeWithTag("page-0").getUnclippedBoundsInRoot()
        compose.mainClock.autoAdvance = false

        destination.performTouchInput { down(center) }
        compose.onNodeWithTag("page-0").assertIsDisplayed()
        compose.runOnIdle {
            assertTrue(pageAtActivation.isEmpty())
            assertTrue("The destination must start cold", 3 !in measures)
        }
        destination.performTouchInput { up() }

        // NavigationItem.onClick runs inside the actual tab activation, before a new frame.
        compose.runOnIdle {
            assertEquals(listOf(3), pageAtActivation)
            assertEquals("Cold page measurement must stay out of the tap handler", listOf(false), measuredAtActivation)
        }
        compose.mainClock.advanceTimeByFrame()
        destination.assertIsSelected()
        assertEquals(viewport, compose.onNodeWithTag("page-3").assertIsDisplayed().getUnclippedBoundsInRoot())
        compose.onNodeWithText("收藏 1").assertIsDisplayed()
        compose.onNodeWithTag("page-0").assertIsNotDisplayed()
    }

    @Test fun revisitingAnOpenedTabKeepsItsListAndOnlyTheVisibleTabHandlesBack() {
        show()
        fun open(index: Int) = compose.onNode(hasText(titles[index]) and hasClickAction()).performClick()
        compose.onNodeWithTag("feed").performScrollToIndex(12)
        compose.onNodeWithText("帖子 13").assertIsDisplayed()
        open(3)
        compose.onNodeWithText("收藏 1").assertIsDisplayed()
        compose.onNodeWithText("帖子 13").assertDoesNotExist()
        val measurements = compose.runOnIdle { measures.toMap() }
        compose.runOnIdle { scrollBy(-33f) }
        compose.runOnIdle {
            assertEquals(measurements[0], measures[0])
            assertTrue(measures.getValue(3) > measurements.getValue(3))
            scrollBy(132f)
        }
        compose.runOnIdle {
            assertEquals(Lifecycle.State.CREATED, tabLifecycles.getValue(0).lifecycle.currentState)
            backDispatcher.onBackPressed()
        }
        open(0)
        compose.onNodeWithText("帖子 13").assertIsDisplayed()
        compose.onNodeWithText("收藏 1").assertDoesNotExist()
        compose.runOnIdle {
            backDispatcher.onBackPressed()
            assertEquals(listOf(3, 0), backTargets)
            assertEquals(listOf(0, 3), compositions)
            assertEquals(listOf(0, 3), requests)
            assertTrue(disposals.isEmpty())
            assertEquals(setOf(0, 3), measures.keys)
        }
    }

    @Test fun switchingFromAFocusedPageReleasesItAndRejectsFocusOnItsHiddenChildren() {
        show()
        compose.runOnIdle { focusRequests.getValue(0).requestFocus() }
        compose.runOnIdle {
            assertEquals(true, pageFocus[0])
            tabSelection.select("3")
        }
        compose.onNodeWithText("收藏 1").assertIsDisplayed()
        compose.runOnIdle {
            assertEquals(false, pageFocus[0])
            assertTrue(!focusRequests.getValue(0).requestFocus())
            assertTrue(focusRequests.getValue(3).requestFocus())
        }
    }

    @Test fun restoresSelectedTabByIdEvenIfExploreWasRemoved() {
        val restoration = StateRestorationTester(compose)
        var includeExplore by mutableStateOf(true)
        lateinit var selection: MainTabSelection
        restoration.setContent {
            selection = rememberMainTabSelection("home")
            val tabs = if (includeExplore) listOf("home", "explore", "notification", "user")
                else listOf("home", "notification", "user")
            Text("${selection.id} at ${tabs.indexOf(selection.id)}")
        }
        compose.runOnIdle { selection.select("notification") }
        compose.onNodeWithText("notification at 2").assertExists()
        compose.runOnIdle { includeExplore = false }
        restoration.emulateSavedInstanceStateRestore()
        compose.onNodeWithText("notification at 1").assertExists()
    }

    @Test fun changingAccountClearsThePreviousTabsModelsAndRememberedContent() {
        var account by mutableStateOf("first")
        val models = mutableListOf<AccountTabProbe>()
        val remembered = mutableListOf<Any>()
        compose.setContent {
            val main: MainViewModel = viewModel()
            MainTabAccountScope(main, account) {
                val probe: AccountTabProbe = viewModel()
                val content = remember { Any() }
                DisposableEffect(probe) {
                    models += probe
                    remembered += content
                    onDispose {}
                }
            }
        }
        compose.runOnIdle {
            models.single().handle["accountNote"] = "first account only"
            account = "second"
        }
        compose.runOnIdle {
            assertEquals(2, models.size)
            assertTrue(models.first().cleared)
            assertTrue(!models.last().cleared)
            assertEquals(null, models.last().handle.get<String>("accountNote"))
            assertTrue(remembered[0] !== remembered[1])
        }
    }

    class AccountTabProbe(val handle: SavedStateHandle) : ViewModel() {
        var cleared = false
        override fun onCleared() { cleared = true }
    }

    @Test fun rapidTapsUseTheLatestPageAndCancellationDoesNotSelect() {
        show()
        val second = compose.onNode(hasText(titles[1]) and hasClickAction())
        val third = compose.onNode(hasText(titles[2]) and hasClickAction())
        val secondCenter = second.fetchSemanticsNode().boundsInRoot.center
        val thirdCenter = third.fetchSemanticsNode().boundsInRoot.center
        compose.mainClock.autoAdvance = false

        second.performTouchInput {
            down(center)
            cancel()
        }
        compose.runOnIdle { assertTrue(pageAtActivation.isEmpty()) }
        compose.onRoot().performTouchInput {
            // Keep the three real down/up pairs in the same frame; click() inserts a dwell time.
            down(secondCenter)
            up()
            down(thirdCenter)
            up()
            down(thirdCenter)
            up()
        }
        compose.runOnIdle {
            assertEquals(listOf(1, 2, 2), pageAtActivation)
            assertEquals(listOf(2), refreshedPages)
        }
        compose.mainClock.advanceTimeByFrame()
        third.assertIsSelected()
        compose.onNodeWithTag("page-2").assertIsDisplayed()
        compose.onNodeWithText("消息 1").assertIsDisplayed()
        compose.runOnIdle {
            assertEquals(listOf(0, 2), compositions)
            assertEquals(setOf(0, 2), measures.keys)
        }
    }

    @Test fun physicalLeftDragAdvancesTabInRtl() {
        show(LayoutDirection.Rtl)
        val first = compose.onNode(hasText(titles[0]) and hasClickAction())
        val second = compose.onNode(hasText(titles[1]) and hasClickAction())
        assertTrue(first.getUnclippedBoundsInRoot().left > second.getUnclippedBoundsInRoot().left)
        first.performTouchInput { swipe(center, center - Offset(width.toFloat() * 1.2f, 0f), 400) }
        second.assertIsSelected()
        second.performTouchInput { swipe(center, center + Offset(width.toFloat() * 1.2f, 0f), 400) }
        first.assertIsSelected()
    }

    @Test fun tapDragAndReselectUseTheDisplayedTabs() {
        show()
        val second = compose.onNode(hasText(titles[1]) and hasClickAction())
        second.performTouchInput { click() }
        second.assertIsSelected()
        second.performTouchInput { swipe(center, center + Offset(width.toFloat() * 1.2f, 0f), 400) }
        val third = compose.onNode(hasText(titles[2]) and hasClickAction())
        third.assertIsSelected()
        third.performTouchInput { click() }
        compose.runOnIdle { assertEquals(listOf(2), refreshedPages) }
        third.performTouchInput { swipe(center, center - Offset(width.toFloat() * 2.2f, 0f), 400) }
        compose.onNode(hasText(titles[0]) and hasClickAction()).assertIsSelected()
    }

    @Config(qualifiers = "zh-rCN-w960dp-h720dp-mdpi")
    @Test fun adaptiveNavigationPreservesSelectedPageWhenTheScreenWidens() {
        var width by mutableStateOf(WindowWidthSizeClass.Compact)
        var posture by mutableStateOf<DevicePosture>(DevicePosture.NormalPosture)
        var selected by mutableStateOf(0)
        val pageSessions = mutableListOf<Unit>()
        compose.setContent {
            val hostView = LocalView.current
            SideEffect { view = hostView }
            MaterialExpressiveTheme {
                CompositionLocalProvider(LocalNavigator provides EmptyDestinationsNavigator) {
                    val items = titles.mapIndexed { index, title ->
                        NavigationItem(
                            id = index.toString(),
                            title = { title },
                            icon = icons[index].first,
                            selectedIcon = icons[index].second,
                            badge = index == 2,
                            badgeText = "7",
                        )
                    }.toImmutableList()
                    NavigationWrapper(selected, { selected = it }, items, mainNavigationType(width, posture), MainNavigationContentPosition.CENTER) {
                        DisposableEffect(Unit) {
                            pageSessions.add(Unit)
                            onDispose { }
                        }
                        Text(titles[selected], modifier = Modifier.padding(24.dp).testTag("active-page"))
                    }
                }
            }
        }
        val destination = compose.onNode(hasText("动态") and hasClickAction())
        destination.assertDoesNotExist()
        compose.runOnIdle { width = WindowWidthSizeClass.Medium }
        destination.performClick().assertIsSelected()
        val railItemWidth = destination.getUnclippedBoundsInRoot().width
        compose.captureReviewImage(view, "nav-rail.png")
        compose.runOnIdle { width = WindowWidthSizeClass.Expanded }
        destination.assertIsSelected()
        assertTrue(destination.getUnclippedBoundsInRoot().width > railItemWidth)
        compose.onNodeWithTag("active-page").assertTextEquals("动态")
        compose.captureReviewImage(view, "nav-drawer.png")
        compose.runOnIdle { posture = DevicePosture.BookPosture(Rect()) }
        assertEquals(railItemWidth, destination.assertIsSelected().getUnclippedBoundsInRoot().width)
        compose.runOnIdle { assertEquals(1, pageSessions.size) }
    }

    @Test fun officialBarProvidesOneSelectedAccessibleDestinationAfterReversal() {
        show()
        val from = compose.onNode(hasText(titles[0]) and hasClickAction())
        val to = compose.onNode(hasText(titles[2]) and hasClickAction())
        compose.onAllNodes(isSelectable()).assertCountEquals(titles.size)
        to.assert(hasStateDescription("217 条未读消息"))
        val bar = compose.onNodeWithTag("navigation-bar").getUnclippedBoundsInRoot()
        var end = bar.left
        titles.forEachIndexed { index, title ->
            val item = compose.onNode(hasText(title) and hasClickAction()).assertIsDisplayed()
            val bounds = item.getUnclippedBoundsInRoot()
            assertEquals(bar.width.value / titles.size, bounds.width.value, 1f)
            assertTrue(bounds.left >= end && bounds.right <= bar.right)
            assertTrue(bounds.height >= 48.dp && bounds.top >= bar.top && bounds.bottom <= bar.bottom)
            end = bounds.right
            val icon = compose.onNodeWithTag("navigation-icon-$index", useUnmergedTree = true)
                .assertIsDisplayed().getUnclippedBoundsInRoot()
            assertEquals(24.dp, icon.width)
            assertEquals(24.dp, icon.height)
            assertTrue(icon.left >= bounds.left && icon.right <= bounds.right && icon.top >= bounds.top)
            val label = compose.onNode(hasText(title) and hasAnyAncestor(isSelectable()), useUnmergedTree = true)
                .assertIsDisplayed().getUnclippedBoundsInRoot()
            assertTrue(label.top >= icon.bottom && label.bottom <= bounds.bottom)
        }
        to.performClick()
        to.assertIsSelected()
        from.performClick()
        from.assertIsSelected()
        compose.onAllNodes(isSelected()).assertCountEquals(1)
    }
}
