package com.huanchengfly.tieba.post.ui.page.thread

import android.graphics.Bitmap
import android.graphics.Color
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.click
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeUp
import androidx.compose.ui.test.swipeDown
import androidx.compose.ui.test.swipeLeft
import androidx.compose.ui.test.swipeRight
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.isToggleable
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToIndex
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.unit.dp
import androidx.navigation.NavType
import androidx.navigation.NavHostController
import androidx.navigation.navArgument
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.huanchengfly.tieba.post.MainActivityV2
import com.huanchengfly.tieba.post.R
import com.huanchengfly.tieba.post.api.models.protos.SimpleForum
import com.huanchengfly.tieba.post.api.models.protos.contentRenders
import com.huanchengfly.tieba.post.api.models.protos.subPosts
import com.huanchengfly.tieba.post.arch.BaseComposeActivity.Companion.LocalWindowSizeClass
import com.huanchengfly.tieba.post.arch.wrapImmutable
import com.huanchengfly.tieba.post.ui.capturePhoneReview
import com.huanchengfly.tieba.post.ui.common.PicContentRender
import com.huanchengfly.tieba.post.ui.common.ProvideBackDispatcher
import com.huanchengfly.tieba.post.ui.common.authorSwipeEnter
import com.huanchengfly.tieba.post.ui.common.authorSwipeExit
import com.huanchengfly.tieba.post.ui.common.SwipeBackHost
import com.huanchengfly.tieba.post.ui.common.pageBackEnter
import com.huanchengfly.tieba.post.ui.common.pageBackExit
import com.huanchengfly.tieba.post.ui.common.theme.compose.TiebaLiteTheme
import com.huanchengfly.tieba.post.ui.common.windowsizeclass.calculateWindowSizeClass
import com.huanchengfly.tieba.post.ui.page.ProvideNavigator
import com.huanchengfly.tieba.post.ui.page.main.groups.ForumGroup
import com.huanchengfly.tieba.post.ui.page.main.groups.GroupForum
import com.huanchengfly.tieba.post.ui.page.main.groups.ForumGroupEditor
import com.huanchengfly.tieba.post.ui.page.main.groups.ForumGroupsScreen
import com.huanchengfly.tieba.post.ui.page.user.UserProfileSwipePreview
import com.huanchengfly.tieba.post.ui.page.subposts.SubPostItem
import com.huanchengfly.tieba.post.ui.page.subposts.SubPostItemData
import com.huanchengfly.tieba.post.ui.page.subposts.SubPostsHeading
import com.huanchengfly.tieba.post.ui.page.subposts.SubPostsTopBar
import com.huanchengfly.tieba.post.ui.widgets.compose.MyLazyColumn
import com.huanchengfly.tieba.post.ui.widgets.compose.MyScaffold
import com.ramcosta.composedestinations.navigation.EmptyDestinationsNavigator
import kotlinx.coroutines.launch
import kotlinx.collections.immutable.toImmutableList
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File
import kotlin.math.abs

@RunWith(AndroidJUnit4::class)
class PixelDiscussionReviewTest {
    @get:Rule val compose = createAndroidComposeRule<MainActivityV2>()
    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private val target get() = instrumentation.targetContext
    private var replyClicks = 0
    private var nestedReplyClicks = 0
    private var authorVisits = 0

    private fun picture(name: String): PicContentRender {
        val file = File(target.cacheDir, "$name.png")
        instrumentation.context.assets.open(file.name).use { source ->
            file.outputStream().use { source.copyTo(it) }
        }
        return PicContentRender(Uri.fromFile(file).toString(), "", false, 0, 720, 284, name)
    }

    @Test fun swipeRightUsesThePageBackHandlerOnlyPastThreshold() {
        var exits = 0
        val activity = compose.activity
        compose.runOnUiThread {
            activity.setContent {
                TiebaLiteTheme {
                    SwipeBackHost(Modifier.testTag("nested-back-handler"), wideTouchArea = true) {
                        BackHandler { exits++ }
                        Box(Modifier.fillMaxSize())
                    }
                }
            }
        }
        val viewport = compose.onNodeWithTag("nested-back-handler")
        viewport.performTouchInput {
            down(Offset(width * .23f, height * .5f))
            moveTo(Offset(width * .65f, height * .5f))
            cancel()
        }
        viewport.performTouchInput { swipeRight(startX = width * .23f, endX = width * .30f) }
        compose.runOnIdle { assertTrue(exits == 0) }
        viewport.performTouchInput { swipeRight(startX = width * .23f, endX = width * .75f) }
        compose.runOnIdle { assertTrue(exits == 1) }
    }

    @Test fun swipingBackRevealsThePreviousDestinationBeforeRelease() {
        val activity = compose.activity
        compose.runOnUiThread {
            activity.setContent {
                TiebaLiteTheme {
                    ProvideBackDispatcher(predictive = false) {
                        val nav = rememberNavController()
                        SwipeBackHost(Modifier.testTag("return-viewport")) {
                            NavHost(
                                nav, startDestination = "feed",
                                enterTransition = { EnterTransition.None },
                                exitTransition = { ExitTransition.None },
                                popEnterTransition = { pageBackEnter() },
                                popExitTransition = { pageBackExit() },
                            ) {
                                composable("feed") {
                                    Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.primaryContainer)
                                        .testTag("previous-feed")) {
                                        Button(onClick = { nav.navigate("post") }) { Text("打开帖子") }
                                    }
                                }
                                composable("post") {
                                    Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.surface)
                                        .testTag("current-post"))
                                }
                            }
                        }
                    }
                }
            }
        }

        compose.onNodeWithText("打开帖子").performClick()
        val viewport = compose.onNodeWithTag("return-viewport")
        val post = compose.onNodeWithTag("current-post")
        val previous = compose.onNodeWithTag("previous-feed")
        val atRest = post.fetchSemanticsNode().boundsInRoot.left
        previous.assertDoesNotExist()
        viewport.performTouchInput { swipeRight(startX = width * .4f, endX = width * .8f) }
        post.assertIsDisplayed()
        viewport.performTouchInput {
            down(Offset(width * 0.14f, height * 0.54f))
            moveTo(Offset(width * 0.57f, height * 0.54f))
        }
        previous.assertIsDisplayed()
        val movedPost = post.fetchSemanticsNode().boundsInRoot
        assertTrue(movedPost.left > atRest + 8f)
        assertTrue(previous.fetchSemanticsNode().boundsInRoot.right >= movedPost.left)
        compose.capturePhoneReview("thread-return-preview")
        viewport.performTouchInput { cancel() }
        previous.assertDoesNotExist()
        assertTrue(abs(post.fetchSemanticsNode().boundsInRoot.left - atRest) < 1f)
        viewport.performTouchInput { swipeRight(startX = width * 0.14f, endX = width * 0.75f) }
        previous.assertIsDisplayed()
        post.assertDoesNotExist()
    }

    @Test fun authorProfileSlidesInWithThePointerAndContinuesIntoTheDestination() {
        val activity = compose.activity
        var committedProgress = 0f
        compose.runOnUiThread {
            activity.setContent {
                TiebaLiteTheme {
                    val nav = rememberNavController()
                    var foreground by remember { mutableStateOf(true) }
                    NavHost(
                        nav, startDestination = "post",
                        modifier = Modifier.fillMaxSize().testTag("author-swipe-viewport"),
                        enterTransition = {
                            val progress = targetState.arguments?.getFloat("progress") ?: 0f
                            if (progress > 0f) authorSwipeEnter(progress) else EnterTransition.None
                        },
                        exitTransition = {
                            val progress = targetState.arguments?.getFloat("progress") ?: 0f
                            if (progress > 0f) authorSwipeExit(progress) else ExitTransition.None
                        },
                    ) {
                        composable("post") {
                            ThreadAuthorSwipeArea(
                                authorId = 41L,
                                foreground = foreground,
                                onOpen = { _, progress ->
                                    committedProgress = progress
                                    foreground = false
                                    nav.navigate("author/$progress")
                                },
                                authorPreview = { UserProfileSwipePreview("北岸徒步", null) },
                            ) {
                                Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.secondaryContainer)
                                    .testTag("swiped-post")) {
                                    Text("周末沿江路线", Modifier.padding(32.dp))
                                }
                            }
                        }
                        composable("author/{progress}", arguments = listOf(navArgument("progress") { type = NavType.FloatType })) {
                            UserProfileSwipePreview("北岸徒步", null, onBack = { nav.navigateUp() })
                        }
                    }
                }
            }
        }

        val viewport = compose.onNodeWithTag("author-swipe-viewport")
        val post = compose.onNodeWithTag("swiped-post")
        val edge = post.fetchSemanticsNode().boundsInRoot.right
        viewport.performTouchInput {
            down(Offset(width * .83f, height * .53f))
            moveTo(Offset(width * .42f, height * .53f))
        }
        assertTrue(post.fetchSemanticsNode().boundsInRoot.right < edge - 8f)
        compose.capturePhoneReview("thread-author-swipe-preview")
        viewport.performTouchInput { cancel() }
        assertTrue(abs(post.fetchSemanticsNode().boundsInRoot.right - edge) < 1f)
        compose.runOnIdle { assertTrue(committedProgress == 0f) }

        viewport.performTouchInput { swipeLeft(startX = width * .81f, endX = width * .24f) }
        compose.onNodeWithText("北岸徒步").assertIsDisplayed()
        post.assertDoesNotExist()
        compose.runOnIdle { assertTrue(committedProgress in .1f..0.9f) }
    }

    @Test fun fullScreenForumGroupEditorFiltersSelectsAndSaves() {
        val activity = compose.activity
        val androidForum = GroupForum(41, "安卓")
        var saved: ForumGroup? = null
        compose.runOnUiThread {
            activity.setContent {
                TiebaLiteTheme {
                    var groups by remember { mutableStateOf(emptyList<ForumGroup>()) }
                    val nav = rememberNavController()
                    GroupNavigationFixture(nav, groups, androidForum) { group ->
                        saved = group
                        groups = listOf(group)
                    }
                }
            }
        }

        compose.onNodeWithContentDescription("新建吧组").performClick()
        compose.onNodeWithText("分组名称").performTextReplacement("数码")
        compose.onNodeWithText("搜索关注的吧").performTextReplacement("安卓")
        compose.onNode(hasText("安卓") and isToggleable()).performClick()
        compose.onNodeWithText("已选 1 个吧").assertIsDisplayed()
        compose.capturePhoneReview("forum-group-fullscreen-editor")
        compose.onNodeWithText("保存").performClick()
        compose.onNodeWithText("数码").assertIsDisplayed()
        compose.runOnIdle { assertTrue(saved?.forums == listOf(androidForum)) }
    }

    @Composable
    private fun GroupNavigationFixture(
        nav: NavHostController,
        groups: List<ForumGroup>,
        androidForum: GroupForum,
        onSave: (ForumGroup) -> Unit,
    ) {
        SwipeBackHost {
            NavHost(nav, startDestination = "groups",
                popEnterTransition = { pageBackEnter() }, popExitTransition = { pageBackExit() }) {
                composable("groups") {
                    ForumGroupsScreen(groups, onCreate = { nav.navigate("group-editor") }, onEdit = {}, onDismiss = {})
                }
                composable("group-editor") {
                    ForumGroupEditor(
                        groups, listOf(androidForum, GroupForum(25, "摄影")), group = null,
                        onDismiss = { nav.navigateUp() },
                        onSave = { name, forums ->
                            onSave(ForumGroup("device-group", name, forums))
                            nav.navigateUp()
                        },
                        onDelete = null,
                    )
                }
            }
        }
    }

    @Test fun reviewThreadFiltersAndOpenNestedReplies() {
        val topicPicture = picture("trail-map")
        val floorPicture = picture("trail-profile")
        val activity = compose.activity
        compose.runOnUiThread {
            activity.setContent {
                CompositionLocalProvider(LocalWindowSizeClass provides calculateWindowSizeClass(activity)) {
                    TiebaLiteTheme {
                        ProvideNavigator(EmptyDestinationsNavigator) { Discussion(topicPicture, floorPicture) }
                    }
                }
            }
        }
        compose.onNodeWithText(DiscussionSample.topicTitle).assertIsDisplayed()
        val replyAction = compose.onNodeWithContentDescription(target.getString(R.string.login_to_reply))
        val returnAction = compose.onNodeWithContentDescription(target.getString(R.string.thread_return_to_topic))
        val menuAction = compose.onNodeWithContentDescription(target.getString(R.string.btn_more))
        val replyBounds = replyAction.assertIsDisplayed().fetchSemanticsNode().boundsInRoot
        val returnBounds = returnAction.assertIsDisplayed().fetchSemanticsNode().boundsInRoot
        val menuBounds = menuAction.assertIsDisplayed().fetchSemanticsNode().boundsInRoot
        assertTrue(returnBounds.bottom <= replyBounds.top && menuBounds.bottom < returnBounds.top)
        assertTrue(abs(returnBounds.right - replyBounds.right) < 1f)
        assertTrue(abs(returnBounds.width - replyBounds.width) < 1f)
        assertTrue(abs(returnBounds.height - replyBounds.height) < 1f)
        menuAction.performClick()
        compose.onNode(
            hasText(target.getString(R.string.title_see_lz)) and hasAnyAncestor(hasTestTag("thread-menu"))
        ).assertDoesNotExist()
        compose.onNodeWithText(target.getString(R.string.title_agree) + " 18").performClick()
        compose.onNodeWithText(target.getString(R.string.thread_liked) + " 19").assertIsDisplayed()
        val copyLink = compose.onNodeWithText(target.getString(R.string.title_copy_link)).assertIsDisplayed()
        compose.capturePhoneReview("discussion-menu")
        copyLink.performClick()
        replyAction.performClick()
        compose.runOnIdle { assertTrue(replyClicks == 1) }
        capture("discussion-topic", Color.rgb(165, 83, 50))
        compose.onNodeWithTag("discussion").performScrollToIndex(3)
        val end = compose.onNodeWithTag("discussion-last-row").assertIsDisplayed().fetchSemanticsNode().boundsInRoot
        assertTrue(end.bottom <= returnAction.fetchSemanticsNode().boundsInRoot.top)
        val list = compose.onNodeWithTag("discussion")
        list.performScrollToIndex(0)
        list.performTouchInput { swipeUp() }
        returnAction.assertDoesNotExist()
        replyAction.assertDoesNotExist()
        compose.capturePhoneReview("discussion-actions-hidden")
        list.performTouchInput { swipeDown() }
        returnAction.assertIsDisplayed()
        replyAction.assertIsDisplayed()
        returnAction.performClick()
        compose.onNodeWithText(DiscussionSample.topicTitle).assertIsDisplayed()
        list.performTouchInput { swipeRight(startX = width * 0.2f, endX = width * 0.8f) }
        list.performTouchInput { swipeLeft(startX = width * 0.45f, endX = width * 0.15f) }
        list.performTouchInput { swipeLeft(startX = width * 0.8f, endX = width * 0.7f) }
        compose.runOnIdle { assertTrue(authorVisits == 0) }
        list.performTouchInput { swipeLeft(startX = width * 0.8f, endX = width * 0.2f) }
        compose.runOnIdle { assertTrue(authorVisits == 1) }

        val onlyAuthor = compose.onNode(hasText(target.getString(R.string.title_see_lz)) and hasClickAction())
        onlyAuthor.performClick().assertIsSelected()
        compose.onNodeWithText(DiscussionSample.floor.content.single().text).assertDoesNotExist()
        compose.onNode(hasText(target.getString(R.string.text_all)) and hasClickAction()).performClick().assertIsSelected()
        compose.onNodeWithTag("discussion").performScrollToIndex(1)
        val firstReply = compose.onNodeWithText(DiscussionSample.children.first().content.last().text, useUnmergedTree = true)
        firstReply.assertIsDisplayed()
        capture("discussion-preview", Color.rgb(36, 75, 71))

        // A physical tap on the body bubbles to the production reply preview's clickable parent.
        firstReply.performTouchInput { click() }
        compose.onNodeWithText(target.getString(R.string.title_sub_posts_header, DiscussionSample.children.size)).assertIsDisplayed()
        replyAction.assertIsDisplayed().performClick()
        compose.runOnIdle { assertTrue(nestedReplyClicks == 1) }
        capture("discussion-expanded", Color.rgb(36, 75, 71))
    }

    private fun capture(name: String, pictureColor: Int) {
        val directory = File(target.filesDir, "phone-review").apply { mkdirs() }
        compose.waitForIdle()
        compose.waitUntil(15_000) {
            val raw = instrumentation.uiAutomation.takeScreenshot() ?: return@waitUntil false
            val image = if (raw.config == Bitmap.Config.HARDWARE) {
                raw.copy(Bitmap.Config.ARGB_8888, false).also { raw.recycle() }
            } else raw
            try {
                // Wait for the actual decoded sample image, rather than accepting an image placeholder.
                var matches = 0
                for (y in 0 until image.height step 8) for (x in 0 until image.width step 8) {
                    val pixel = image.getPixel(x, y)
                    if (abs(Color.red(pixel) - Color.red(pictureColor)) <= 3 &&
                        abs(Color.green(pixel) - Color.green(pictureColor)) <= 3 &&
                        abs(Color.blue(pixel) - Color.blue(pictureColor)) <= 3) matches++
                }
                if (matches < 16) return@waitUntil false
                File(directory, "$name.png").outputStream().use { image.compress(Bitmap.CompressFormat.PNG, 100, it) }
            } finally {
                image.recycle()
            }
        }
    }

    @OptIn(ExperimentalFoundationApi::class, ExperimentalMaterial3Api::class)
    @Composable
    private fun Discussion(topicPicture: PicContentRender, floorPicture: PicContentRender) {
        val topic = DiscussionSample.topic
        val floor = DiscussionSample.floor
        var onlyAuthor by remember { mutableStateOf(false) }
        var expanded by remember { mutableStateOf(false) }
        var agreed by remember { mutableStateOf(false) }
        var menuOpen by remember { mutableStateOf(false) }
        val hideActions = rememberThreadActionScroll(topic.id)
        if (menuOpen) {
            ModalBottomSheet(
                onDismissRequest = { menuOpen = false },
                sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
                dragHandle = { ThreadMenuDragHandle() },
            ) {
                ThreadMenu(
                    hasAgreed = agreed, agreeNum = if (agreed) 19 else 18, isCollected = false, isImmersiveMode = false, isDesc = false, canDelete = { false },
                    onAgree = { agreed = !agreed }, onCollectClick = {}, onImmersiveModeClick = {}, onDescClick = {}, onJumpPageClick = {},
                    onShareClick = {}, onCopyLinkClick = { menuOpen = false }, onReportClick = {}, onDeleteClick = {},
                    modifier = Modifier.testTag("thread-menu"),
                )
            }
        }
        val listState = key(expanded) { rememberLazyListState() }
        val scope = rememberCoroutineScope()
        val topicContent = remember { (topic.contentRenders + topicPicture).toImmutableList() }
        val floorContent = remember { (floor.contentRenders + floorPicture).toImmutableList() }
        MyScaffold(
            topBar = {
                if (expanded) SubPostsTopBar(floor.floor, { expanded = false }, { expanded = false })
                else ThreadTopBar(SimpleForum(name = "徒步").wrapImmutable(), {}, {}, onMore = { menuOpen = true })
            },
            floatingActionButton = {
                ThreadFloatingActions(
                    signedIn = false,
                    onClickReply = if (expanded) ({ nestedReplyClicks++ }) else ({ replyClicks++ }),
                    onReturnToTopic = if (expanded) null else ({ scope.launch { listState.scrollToItem(0) } }),
                    scroll = if (expanded) null else hideActions,
                )
            },
        ) { padding ->
            key(expanded) {
                ThreadAuthorSwipeArea(
                    authorId = if (expanded) null else requireNotNull(topic.author).id,
                    onOpen = { _, _ -> authorVisits++ },
                    modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.surface).padding(padding)
                        .navigationBarsPadding()
                        .then(if (expanded) Modifier else Modifier.nestedScroll(hideActions)),
                ) {
                    MyLazyColumn(
                        Modifier.fillMaxSize().testTag("discussion"),
                        state = listState,
                        contentPadding = PaddingValues(bottom = threadActionsClearance(true, !expanded)),
                    ) {
                        if (expanded) {
                            item {
                                PostCard(floor.wrapImmutable(), floorContent, showSubPosts = false, discussionRole = DiscussionRole.ParentFloor)
                            }
                            stickyHeader { SubPostsHeading(DiscussionSample.children.size) }
                            items(DiscussionSample.children, key = { it.id }) { child -> SubPostItem(SubPostItemData(child)) }
                        } else {
                            item {
                                TopicSurface {
                                    PostCard(topic.wrapImmutable(), topicContent, showSubPosts = false, discussionRole = DiscussionRole.Topic,
                                        threadAuthorId = topic.author!!.id, threadTitle = DiscussionSample.topicTitle)
                                }
                            }
                            stickyHeader { ThreadRepliesHeader(269, onlyAuthor) { onlyAuthor = it } }
                            if (!onlyAuthor) item {
                                PostCard(floor.wrapImmutable(), floorContent, floor.subPosts, threadAuthorId = topic.author!!.id,
                                    onOpenSubPosts = { expanded = true }, onSubPostAgree = {})
                            }
                            if (!onlyAuthor) item {
                                Text("最后一条回复", Modifier.testTag("discussion-last-row"))
                            }
                        }
                    }
                }
            }
        }
    }
}
