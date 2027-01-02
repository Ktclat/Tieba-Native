package com.huanchengfly.tieba.post.ui

import android.accessibilityservice.AccessibilityServiceInfo
import android.app.Instrumentation
import android.content.ContentUris
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Color
import android.net.Uri
import android.os.SystemClock
import android.provider.MediaStore
import android.view.KeyEvent
import android.view.MotionEvent
import android.view.accessibility.AccessibilityNodeInfo
import androidx.activity.compose.setContent
import androidx.activity.compose.LocalActivityResultRegistryOwner
import androidx.activity.result.ActivityResultRegistry
import androidx.activity.result.ActivityResultRegistryOwner
import androidx.activity.result.contract.ActivityResultContract
import androidx.core.app.ActivityOptionsCompat
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import com.huanchengfly.tieba.post.dataStore
import com.huanchengfly.tieba.post.ui.page.settings.about.AboutPage
import com.huanchengfly.tieba.post.utils.AppIconUtil
import com.huanchengfly.tieba.post.utils.LauncherIcons
import kotlinx.coroutines.runBlocking
import com.huanchengfly.tieba.post.ui.page.reply.InlineReplyComposer
import com.huanchengfly.tieba.post.ui.page.reply.ReplyArgs
import com.huanchengfly.tieba.post.ui.page.reply.ReplyPageContent
import com.huanchengfly.tieba.post.ui.page.reply.ReplyViewModel
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.ui.test.performScrollToIndex
import com.huanchengfly.tieba.post.ui.widgets.compose.MyScaffold
import androidx.compose.ui.test.onAllNodesWithContentDescription
import com.huanchengfly.tieba.post.api.models.protos.PbContent
import com.huanchengfly.tieba.post.api.models.protos.SubPost
import com.huanchengfly.tieba.post.api.models.protos.subPosts
import com.huanchengfly.tieba.post.ui.page.ProvideNavigator
import com.huanchengfly.tieba.post.ui.page.thread.DiscussionSample
import com.huanchengfly.tieba.post.ui.page.thread.SubPostItem as PreviewReply
import com.huanchengfly.tieba.post.ui.page.subposts.SubPostItem
import com.huanchengfly.tieba.post.ui.page.subposts.SubPostItemData
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.click
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasStateDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isDisplayed
import androidx.compose.ui.test.isSelected
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.longClick
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.huanchengfly.tieba.post.MainActivityV2
import com.huanchengfly.tieba.post.R
import com.huanchengfly.tieba.post.api.models.TopicAuthorBean
import com.huanchengfly.tieba.post.api.models.TopicDetailDataBean
import com.huanchengfly.tieba.post.api.models.TopicMediaBean
import com.huanchengfly.tieba.post.api.models.TopicForumBean
import com.huanchengfly.tieba.post.api.models.TopicInfoBean
import com.huanchengfly.tieba.post.api.models.TopicThreadBean
import com.huanchengfly.tieba.post.api.models.TopicThreadEntryBean
import com.huanchengfly.tieba.post.api.models.TopicThreadListBean
import com.huanchengfly.tieba.post.api.models.protos.topicList.NewTopicList
import com.huanchengfly.tieba.post.ui.page.hottopic.detail.HotTopicDetailContent
import com.huanchengfly.tieba.post.ui.page.hottopic.detail.HotTopicDetailState
import com.huanchengfly.tieba.post.ui.page.hottopic.list.HotTopicRankCard
import com.huanchengfly.tieba.post.ui.page.settings.backup.BackupRestoreDialog
import com.huanchengfly.tieba.post.ui.page.settings.backup.BackupSection
import com.huanchengfly.tieba.post.ui.page.settings.backup.LocalBackup
import com.huanchengfly.tieba.post.api.models.protos.frsPage.Classify
import com.huanchengfly.tieba.post.api.models.protos.frsPage.ForumInfo
import com.huanchengfly.tieba.post.arch.wrapImmutable
import com.huanchengfly.tieba.post.arch.BaseComposeActivity.Companion.LocalWindowSizeClass
import com.huanchengfly.tieba.post.models.PhotoViewData
import com.huanchengfly.tieba.post.models.PicItem
import com.huanchengfly.tieba.post.models.database.Account
import com.huanchengfly.tieba.post.models.database.History
import com.huanchengfly.tieba.post.utils.EmoticonManager
import com.huanchengfly.tieba.post.ui.common.theme.compose.TiebaLiteTheme
import com.huanchengfly.tieba.post.ui.common.windowsizeclass.calculateWindowSizeClass
import com.huanchengfly.tieba.post.ui.page.forum.ForumContent
import com.huanchengfly.tieba.post.ui.page.forum.ForumPartialChange
import com.huanchengfly.tieba.post.ui.page.forum.ForumUiState
import com.huanchengfly.tieba.post.ui.page.forum.forumSortPreference
import com.huanchengfly.tieba.post.ui.page.forum.threadlist.GoodClassifyTabs
import com.huanchengfly.tieba.post.ui.widgets.compose.NetworkImage
import com.huanchengfly.tieba.post.ui.widgets.compose.ProvideShouldLoad
import com.huanchengfly.tieba.post.utils.HistoryUtil
import com.ramcosta.composedestinations.navigation.EmptyDestinationsNavigator
import java.io.File
import java.util.concurrent.atomic.AtomicReference
import kotlinx.collections.immutable.persistentListOf
import kotlinx.coroutines.delay
import kotlin.math.abs
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TestWatcher
import org.junit.runner.Description
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class PixelForumGalleryTest {
    @get:Rule(order = 0) val compose = createAndroidComposeRule<MainActivityV2>()
    @get:Rule(order = 1) val failureScreen = object : TestWatcher() {
        override fun failed(e: Throwable, description: Description) {
            runCatching { capture("unexpected-${description.methodName}") }
        }
    }
    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private val target get() = instrumentation.targetContext
    private val device get() = instrumentation.uiAutomation
    private val directory get() = File(target.filesDir, "phone-review").apply { mkdirs() }

    private fun installContent(content: @Composable () -> Unit) {
        val activity = compose.activity
        compose.runOnUiThread {
            activity.setContent {
                CompositionLocalProvider(LocalWindowSizeClass provides calculateWindowSizeClass(activity)) {
                    TiebaLiteTheme { content() }
                }
            }
        }
    }

    private fun awaitText(text: String) {
        compose.waitUntil(20_000) { compose.onAllNodes(hasText(text)).fetchSemanticsNodes().isNotEmpty() }
    }

    private fun tapText(text: String) {
        awaitText(text)
        compose.onNodeWithText(text).assertIsDisplayed().performTouchInput { click() }
    }

    private fun capture(
        name: String,
        photoColor: Int? = null,
        preferChooserPreview: Boolean = false,
        thumbnail: Boolean = false,
    ) {
        val end = SystemClock.uptimeMillis() + 12_000
        while (true) {
            val raw = checkNotNull(device.takeScreenshot())
            val frame = if (raw.config == Bitmap.Config.HARDWARE) {
                raw.copy(Bitmap.Config.ARGB_8888, false).also { raw.recycle() }
            } else raw
            try {
                // The viewer has a large centered image. Android chooses its own preview bounds.
                val smallPreview = preferChooserPreview || thumbnail
                val ys = if (smallPreview) 0 until frame.height else frame.height / 3 until 2 * frame.height / 3
                val xs = if (smallPreview) 0 until frame.width else frame.width / 8 until 7 * frame.width / 8
                val minimumSamples = if (smallPreview) 12 else 140
                val hasPhoto = photoColor == null || (ys step 24).sumOf { y ->
                    (xs step 24).count { x ->
                        val c = frame.getPixel(x, y)
                        abs(Color.red(c) - Color.red(photoColor)) < 5 &&
                            abs(Color.green(c) - Color.green(photoColor)) < 5 &&
                            abs(Color.blue(c) - Color.blue(photoColor)) < 5
                    }
                } > minimumSamples
                val expired = SystemClock.uptimeMillis() >= end
                // An OS release can omit media previews; URI, type and bytes are tested separately.
                if (hasPhoto || (preferChooserPreview && expired)) {
                    File(directory, "$name.png").outputStream().use { check(frame.compress(Bitmap.CompressFormat.PNG, 100, it)) }
                    return
                }
                check(!expired) { "Expected fixture image did not become visible on $name" }
            } finally {
                frame.recycle()
            }
            SystemClock.sleep(120)
        }
    }

    @Test fun shareCommentExportsTheRenderedCardAsPng() {
        val body = "山间步道旁有一片竹林"
        val observed = AtomicReference<Intent>()
        val monitor = object : Instrumentation.ActivityMonitor() {
            override fun onStartActivity(intent: Intent): Instrumentation.ActivityResult? {
                if (intent.action != Intent.ACTION_CHOOSER) return null
                observed.set(intent)
                return Instrumentation.ActivityResult(0, null)
            }
        }
        installContent {
            ProvideNavigator(EmptyDestinationsNavigator) {
                com.huanchengfly.tieba.post.ui.page.thread.PostCard(
                    postHolder = com.huanchengfly.tieba.post.api.models.protos.Post(id = 92, floor = 2).wrapImmutable(),
                    contentRenders = persistentListOf(com.huanchengfly.tieba.post.ui.common.TextContentRender(body)),
                    onMenuCopyClick = {},
                )
            }
        }
        instrumentation.addMonitor(monitor)
        try {
            compose.onNodeWithText(body).performTouchInput { longClick() }
            tapText("分享长图")
            compose.waitUntil(10_000) { observed.get() != null }
            val send = checkNotNull(observed.get().getParcelableExtra(Intent.EXTRA_INTENT, Intent::class.java))
            assertEquals(Intent.ACTION_SEND, send.action)
            assertEquals("image/png", send.type)
            assertTrue(send.flags and Intent.FLAG_GRANT_READ_URI_PERMISSION != 0)
            val stream = checkNotNull(send.getParcelableExtra(Intent.EXTRA_STREAM, Uri::class.java))
            val bitmap = target.contentResolver.openInputStream(stream)!!.use { android.graphics.BitmapFactory.decodeStream(it) }!!
            try {
                assertTrue(bitmap.width > 100 && bitmap.height > 100)
                val pixels = IntArray(bitmap.width * bitmap.height)
                bitmap.getPixels(pixels, 0, bitmap.width, 0, 0, bitmap.width, bitmap.height)
                assertTrue(pixels.count { it != pixels.first() } > 100)
                File(directory, "comment-share.png").outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
            } finally {
                bitmap.recycle()
            }
        } finally {
            instrumentation.removeMonitor(monitor)
        }
    }

    @Test fun openForumFromHistoryRetryReturnAndShowForumData() {
        val name = "徒步"
        val title = target.getString(R.string.title_forum, name)
        val history = target.getString(R.string.title_history)
        val forums = target.getString(R.string.title_history_forum)
        val retry = target.getString(R.string.button_retry)
        HistoryUtil.saveHistory(History(title = title, data = name, type = HistoryUtil.TYPE_FORUM), async = false)
        tapText("我")
        tapText(history)
        tapText(forums)
        repeat(2) { visit ->
            // A physical tap uses the real history row, navigator, page ViewModels and offline request.
            tapText(title)
            awaitText(retry)
            compose.onNodeWithText(title).assertIsDisplayed()
            compose.onNodeWithText(target.getString(R.string.text_load_failed)).assertIsDisplayed()
            if (visit == 0) {
                capture("forum-missing")
                tapText(retry)
                awaitText(retry)
            }
            compose.onNodeWithContentDescription(target.getString(R.string.button_back)).performTouchInput { click() }
            awaitText(forums)
        }
        // Guest API traffic is unavailable in the emulator. Exercise the production success state
        // with a decoded forum containing no sign-in info, avatar or good categories.
        val info = ForumInfo(
            id = 63L, name = name, member_num = 502, thread_num = 187,
            slogan = "交流路线、装备与周末户外见闻",
        )
        val state = ForumPartialChange.Load.Success(info, tbs = null).reduce(ForumUiState())
        installContent {
            // The production navigation host supplies the surface behind this translucent page.
            Surface(modifier = Modifier.fillMaxSize()) {
                ProvideShouldLoad(false) {
                    val sort by remember(name) { forumSortPreference(target, name) }.collectAsState(initial = 0)
                    ForumContent(name, sort, state, EmptyDestinationsNavigator, {})
                }
            }
        }
        val latest = target.getString(R.string.tab_forum_latest)
        val good = target.getString(R.string.tab_forum_good)
        awaitText(latest)
        val latestTab = compose.onNodeWithText(latest)
        val goodTab = compose.onNodeWithText(good)
        val left = latestTab.assertIsSelected().fetchSemanticsNode().boundsInRoot
        val right = goodTab.fetchSemanticsNode().boundsInRoot
        assertEquals(left.width, right.width, 1f)
        assertEquals(left.right, right.left, 1f)
        assertEquals(left.top, right.top, 1f)
        assertEquals(left.bottom, right.bottom, 1f)
        capture("forum-normal")
        tapText(good)
        goodTab.assertIsSelected()
        capture("forum-good")
        tapText(latest)
        latestTab.assertIsSelected()
        val sortButton = compose.onNodeWithContentDescription(target.getString(R.string.forum_change_sort))
        sortButton.performClick()
        val byReply = target.getString(R.string.title_sort_by_reply)
        val byPost = target.getString(R.string.title_sort_by_send)
        awaitText(byPost)
        compose.onNode(hasText(byReply) and isSelected()).assertIsSelected()
        capture("forum-sort")
        tapText(byPost)
        val changedSort = hasStateDescription(target.getString(R.string.search_current_sort, byPost))
        compose.waitUntil(10_000) { compose.onAllNodes(changedSort).fetchSemanticsNodes().isNotEmpty() }
        sortButton.performClick()
        awaitText(byReply)
        compose.onNode(hasText(byPost) and isSelected()).assertIsSelected()
        tapText(byReply)
        compose.onNodeWithText(title).assertIsDisplayed()

        // The offline forum has no server-supplied categories. Exercise the same production
        // chip row with nonempty data, and capture only that component as a separate fixture.
        val classes = persistentListOf(
            Classify(class_id = 0, class_name = "全部").wrapImmutable(),
            Classify(class_id = 3, class_name = "路线攻略").wrapImmutable(),
            Classify(class_id = 8, class_name = "装备交流").wrapImmutable(),
        )
        installContent {
            Surface(modifier = Modifier.fillMaxSize()) {
                var selected by remember { mutableIntStateOf(0) }
                Box(Modifier.fillMaxSize().statusBarsPadding()) {
                    Box(Modifier.fillMaxWidth().testTag("featured-categories")) {
                        GoodClassifyTabs(classes, selected) { selected = it }
                    }
                }
            }
        }
        tapText("路线攻略")
        compose.onNodeWithText("路线攻略").assertIsSelected()
        val chips = compose.onNodeWithTag("featured-categories").captureToImage().asAndroidBitmap()
        File(directory, "forum-categories.png").outputStream().use { check(chips.compress(Bitmap.CompressFormat.PNG, 100, it)) }
    }

    @Test fun rankedTopicOpensTheRelatedForumAndThreadActions() {
        val topic = NewTopicList(
            topic_id = 190L, topic_name = "周末徒步路线",
            topic_desc = "分享适合周末的步道，以及途中拍下的风景。",
            discuss_num = 128L, topic_tag = 2,
        )
        val threadTitle = "北岸步道沿线照片"
        val details = TopicDetailDataBean(
            topicInfo = TopicInfoBean(name = topic.topic_name, description = topic.topic_desc, discussionCount = topic.discuss_num),
            relatedForums = listOf(TopicForumBean("徒步")),
            relatedThreads = TopicThreadListBean(listOf(TopicThreadEntryBean(
                TopicThreadBean(
                    id = 90L, title = threadTitle, forumName = "徒步", summary = "靠近溪谷的一段缓坡。",
                    replyCount = 32, likes = 52, time = 1700000000,
                    author = TopicAuthorBean(id = 19L, displayName = "青禾"),
                    media = listOf("trail-map", "trail-profile", "trail-map").map {
                        TopicMediaBean(picture = Uri.fromFile(photo(it)).toString(), width = 720, height = 284)
                    },
                ),
            ))),
            hasMore = true,
        )
        var forum: String? = null
        var thread: Long? = null
        var reply: Long? = null
        var author: Long? = null
        installContent {
            var opened by remember { mutableStateOf(false) }
            var loaded by remember { mutableStateOf(false) }
            LaunchedEffect(opened) {
                if (opened) {
                    delay(50)
                    loaded = true
                }
            }
            if (opened) HotTopicDetailContent(
                navigator = EmptyDestinationsNavigator,
                topicName = topic.topic_name, topicDescription = topic.topic_desc, topicImage = "",
                state = HotTopicDetailState(details = details.takeIf { loaded }, loading = !loaded),
                onBack = { opened = false }, onLoad = {}, onOpenWeb = {},
                onOpenForum = { forum = it }, onOpenThread = { thread = it },
                onOpenReplies = { reply = it }, onOpenAuthor = { author = it },
            ) else {
                Box(Modifier.fillMaxSize().statusBarsPadding()) {
                    HotTopicRankCard(0, topic) { opened = true }
                }
            }
        }
        capture("topic-rank")
        tapText(topic.topic_name)
        compose.onNodeWithText("话题详情").assertIsDisplayed()
        awaitText("徒步吧")
        compose.onNodeWithText("徒步吧").assertIsDisplayed()
        compose.onNodeWithText("52").assertIsDisplayed()
        capture("topic-detail", Color.rgb(36, 75, 71), thumbnail = true)
        // The related-forum chip and the card's forum chip have separate actions.
        compose.onNode(hasClickAction() and hasText("徒步"))
            .assertIsDisplayed().performTouchInput { click() }
        compose.onNodeWithText("青禾").assertIsDisplayed()
        compose.onNodeWithContentDescription(target.getString(R.string.open_post_author_profile)).performClick()
        tapText("32")
        compose.onNodeWithText(threadTitle, substring = true, useUnmergedTree = true).performScrollTo()
            .assertIsDisplayed().performTouchInput { click() }
        assertEquals("徒步", forum)
        assertEquals(19L, author)
        assertEquals(90L, reply)
        assertEquals(90L, thread)
    }

    @Test fun backupReviewRestoresOnlySelectedSections() {
        val backup = LocalBackup.decode("""
            {
              "version":2,
              "options":{"hideThreadTopAction":true},
              "filters":{"local_block_regex_forum":"^Example$"},
              "forumGroups":[{"id":"group","name":"数码"}]
            }
        """.trimIndent())
        var selected = emptySet<BackupSection>()
        installContent {
            BackupRestoreDialog(
                backup = backup, signedIn = false, onDismiss = {},
                onRestore = { selected = it },
            )
        }
        compose.onNodeWithText("自定义吧组 · 1 个").assertIsNotEnabled()
        compose.onNodeWithText("外观和阅读设置").performClick()
        capture("backup-restore-review")
        compose.onNodeWithText("恢复所选").performClick()
        assertEquals(setOf(BackupSection.Filters), selected)
    }

    private fun pickedPhoto(): Uri {
        val directory = File(target.cacheDir, ".shareTemp").apply { mkdirs() }
        val image = photo("trail-map").copyTo(File(directory, "picked.png"), overwrite = true)
        return androidx.core.content.FileProvider.getUriForFile(target, "${target.packageName}.share.FileProvider", image)
    }

    private fun photo(name: String): File {
        val file = File(target.cacheDir, "$name.png")
        instrumentation.context.assets.open(file.name).use { source -> file.outputStream().use { source.copyTo(it) } }
        return file
    }

    private fun savedPhotos(): Set<Uri> {
        val collection = MediaStore.Images.Media.EXTERNAL_CONTENT_URI
        val images = mutableSetOf<Uri>()
        target.contentResolver.query(collection, arrayOf(MediaStore.Images.Media._ID),
            "${MediaStore.Images.Media.OWNER_PACKAGE_NAME} = ? AND ${MediaStore.Images.Media.IS_PENDING} = 0",
            arrayOf(target.packageName), null)?.use { rows ->
            while (rows.moveToNext()) images.add(ContentUris.withAppendedId(collection, rows.getLong(0)))
        }
        return images
    }

    private fun awaitForeground(packageName: String, label: String? = null) {
        fun hasLabel(node: AccessibilityNodeInfo): Boolean =
            node.text?.toString() == label || node.contentDescription?.toString() == label ||
                (0 until node.childCount).any { i -> node.getChild(i)?.let(::hasLabel) == true }
        val originalFlags = device.serviceInfo.flags
        device.serviceInfo = device.serviceInfo.apply { flags = flags or AccessibilityServiceInfo.FLAG_REPORT_VIEW_IDS }
        try {
            val end = SystemClock.uptimeMillis() + 15_000
            do {
                val root = device.rootInActiveWindow
                if (root?.packageName == "android" &&
                    root.findAccessibilityNodeInfosByViewId("android:id/immersive_cling_title").isNotEmpty()
                ) {
                    // A fresh system can show its one-time tutorial above the gallery or chooser.
                    // Dismiss only the framework's named confirmation, as a user would.
                    root.findAccessibilityNodeInfosByViewId("android:id/ok").firstOrNull()
                        ?.performAction(AccessibilityNodeInfo.ACTION_CLICK)
                } else if (root?.packageName == packageName &&
                    (label == null || hasLabel(root))
                ) {
                    device.waitForIdle(350, 5_000)
                    if (device.rootInActiveWindow?.packageName == packageName) return
                }
                SystemClock.sleep(100)
            } while (SystemClock.uptimeMillis() < end)
            error("Expected $packageName with label $label, found ${device.rootInActiveWindow?.packageName}")
        } finally {
            device.serviceInfo = device.serviceInfo.apply { flags = originalFlags }
        }
    }

    private fun swipeOutOfGallery(width: Int, middle: Int, previousColor: Int) {
        val startX = width * .14f
        val endX = width * .62f
        val downTime = SystemClock.uptimeMillis()
        fun send(action: Int, x: Float) {
            val event = MotionEvent.obtain(downTime, SystemClock.uptimeMillis(), action, x, middle.toFloat(), 0)
            try {
                event.source = android.view.InputDevice.SOURCE_TOUCHSCREEN
                assertTrue(device.injectInputEvent(event, true))
            } finally {
                event.recycle()
            }
        }
        send(MotionEvent.ACTION_DOWN, startX)
        try {
            repeat(9) { step ->
                send(MotionEvent.ACTION_MOVE, startX + (endX - startX) * (step + 1) / 9)
                SystemClock.sleep(16)
            }
            val deadline = SystemClock.uptimeMillis() + 4_000
            var visible = false
            do {
                val raw = checkNotNull(device.takeScreenshot())
                val frame = if (raw.config == Bitmap.Config.HARDWARE) {
                    raw.copy(Bitmap.Config.ARGB_8888, false).also { raw.recycle() }
                } else raw
                try {
                    val sample = frame.getPixel(frame.width / 10, frame.height * 3 / 4)
                    visible = abs(Color.red(previousColor) - Color.red(sample)) < 12 &&
                        abs(Color.green(previousColor) - Color.green(sample)) < 12 &&
                        abs(Color.blue(previousColor) - Color.blue(sample)) < 12
                    if (visible) File(directory, "gallery-swipe-back.png").outputStream().use {
                        assertTrue(frame.compress(Bitmap.CompressFormat.PNG, 100, it))
                    }
                } finally {
                    frame.recycle()
                }
                if (!visible) SystemClock.sleep(65)
            } while (!visible && SystemClock.uptimeMillis() < deadline)
            assertTrue("The thumbnail screen must be visible behind the shifted gallery", visible)
        } finally {
            send(MotionEvent.ACTION_UP, endX)
        }
    }

    @Test fun reopenReplyEditorAndAttachAPhotoInTheThreadComposer() {
        val uri = pickedPhoto()
        // Keep the phone offline and supply the same result that Android's picker delivers.
        val picker = object : ActivityResultRegistryOwner {
            override val activityResultRegistry = object : ActivityResultRegistry() {
                override fun <I, O> onLaunch(requestCode: Int, contract: ActivityResultContract<I, O>, input: I, options: ActivityOptionsCompat?) {
                    dispatchResult(requestCode, android.app.Activity.RESULT_OK, Intent().setData(uri))
                }
            }
        }
        var mode by mutableIntStateOf(0)
        val model = ReplyViewModel()
        installContent {
            CompositionLocalProvider(LocalActivityResultRegistryOwner provides picker) {
                ProvideNavigator(EmptyDestinationsNavigator) {
                    if (mode != 0) Surface(Modifier.fillMaxSize()) {
                        ReplyPageContent(
                            viewModel = model, onBack = { mode = 0 }, forumId = 42, forumName = "徒步",
                            threadId = if (mode == 1) 77L else 0L, accountId = "review",
                            postId = if (mode == 1) 78L else null,
                            replyUserName = if (mode == 1) "青禾" else null,
                            onThreadPublished = if (mode == 2) ({ _: Long -> }) else null,
                        )
                    }
                }
            }
        }
        repeat(4) {
            compose.runOnIdle { mode = 1 }
            compose.onNodeWithContentDescription(target.getString(R.string.send_reply)).assertIsNotEnabled()
            compose.runOnIdle { mode = 0 }
            compose.waitForIdle()
        }
        compose.runOnIdle { mode = 2 }
        compose.onNodeWithContentDescription(target.getString(R.string.insert_photo)).performClick()
        compose.waitUntil(8_000) { model.uiState.value.selectedImageList.size == 1 }
        val saved = File(requireNotNull(Uri.parse(model.uiState.value.selectedImageList.single()).path))
        assertTrue(saved.canonicalPath.startsWith(target.noBackupFilesDir.canonicalPath + "/draft-images/"))
        assertTrue(saved.readBytes().contentEquals(requireNotNull(target.contentResolver.openInputStream(uri)).use { it.readBytes() }))
        val remove = compose.onNodeWithContentDescription(target.getString(R.string.desc_remove_image))
        compose.waitUntil(8_000) { remove.isDisplayed() }
        compose.onNodeWithContentDescription(target.getString(R.string.desc_add_image)).assertIsDisplayed()
        val activity = compose.activity
        compose.runOnIdle {
            val body = activity.findViewById<android.view.View>(R.id.edit_text)
            check(body.height > 0 && body.getGlobalVisibleRect(android.graphics.Rect()))
        }
        capture("post-image-attached", Color.rgb(247, 245, 237), thumbnail = true)
        remove.performClick()
        compose.waitUntil(8_000) { model.uiState.value.selectedImageList.isEmpty() }
    }

    @Test fun aboutIconFollowsChangesWithoutReopeningThePage() {
        val key = stringPreferencesKey(AppIconUtil.PREF_KEY_APP_ICON)
        fun choose(value: String) = runBlocking { target.dataStore.edit { it[key] = value } }
        choose(LauncherIcons.NEW_ICON)
        try {
            installContent {
                ProvideNavigator(EmptyDestinationsNavigator) {
                    AboutPage(EmptyDestinationsNavigator)
                }
            }
            val icon = compose.onNodeWithContentDescription(target.getString(R.string.app_name))
            fun pixels(color: Int): Int {
                val bitmap = icon.captureToImage().asAndroidBitmap()
                return (0 until bitmap.height step 4).sumOf { y ->
                    (0 until bitmap.width step 4).count { x -> bitmap.getPixel(x, y) == color }
                }
            }
            compose.waitUntil(8_000) { pixels(Color.rgb(49, 95, 201)) < 10 }
            choose(LauncherIcons.OLD_ICON)
            compose.waitUntil(8_000) { pixels(Color.rgb(49, 95, 201)) > 30 }
            compose.capturePhoneReview("about-icon-classic")
        } finally {
            choose(LauncherIcons.NEW_ICON)
        }
    }

    @Test fun dockedReplyKeepsTheDiscussionScrollableAndInsertsAnEmojiAndPhoto() {
        val uri = pickedPhoto()
        val picker = object : ActivityResultRegistryOwner {
            override val activityResultRegistry = object : ActivityResultRegistry() {
                override fun <I, O> onLaunch(
                    requestCode: Int, contract: ActivityResultContract<I, O>, input: I, options: ActivityOptionsCompat?,
                ) {
                    dispatchResult(requestCode, android.app.Activity.RESULT_OK, Intent().setData(uri))
                }
            }
        }
        var open by mutableStateOf(false)
        val recipient = "林间月"
        val targetArgs = ReplyArgs(42, "徒步", 77, 78, 79, replyUserName = recipient)
        val account = Account(uid = "inline-review")
        installContent {
            CompositionLocalProvider(LocalActivityResultRegistryOwner provides picker) {
                ProvideNavigator(EmptyDestinationsNavigator) {
                    MyScaffold(
                        modifier = Modifier.fillMaxSize().statusBarsPadding(),
                        bottomBar = {
                            if (open) InlineReplyComposer(targetArgs, account, null, onLogin = {}, onDismiss = { open = false })
                        },
                    ) { contentPadding ->
                        LazyColumn(Modifier.fillMaxSize().padding(contentPadding).testTag("reply-discussion")) {
                            item {
                                Column(Modifier.padding(16.dp)) {
                                    androidx.compose.material3.Text("林间步道")
                                    androidx.compose.material3.Button(onClick = { open = true }) {
                                        androidx.compose.material3.Text("回复这条评论")
                                    }
                                }
                            }
                            items(24) { index ->
                                androidx.compose.material3.Text(
                                    "第 ${index + 1} 条回复：沿溪步行十分钟就到观景台。",
                                    modifier = Modifier.fillMaxWidth().padding(16.dp),
                                )
                            }
                        }
                    }

                }
            }
        }
        tapText("回复这条评论")
        val recipientLabel = target.getString(R.string.hint_reply, recipient)
        compose.onNodeWithText(recipientLabel).assertIsDisplayed()
        val discussion = compose.onNodeWithTag("reply-discussion")
        discussion.performScrollToIndex(8)
        val scrolledReply = compose.onNodeWithText("第 8 条回复", substring = true)
        scrolledReply.assertIsDisplayed()
        compose.onNodeWithText(recipientLabel).assertIsDisplayed()
        compose.onNodeWithContentDescription(target.getString(R.string.insert_emotions)).performClick()
        val emoji = EmoticonManager.getAllEmoticon().first { it.name.isNotEmpty() }
        compose.onNodeWithContentDescription(target.getString(R.string.emoticon, emoji.name)).performClick()
        androidx.test.espresso.Espresso.onView(androidx.test.espresso.matcher.ViewMatchers.withId(R.id.edit_text))
            .check(androidx.test.espresso.assertion.ViewAssertions.matches(
                androidx.test.espresso.matcher.ViewMatchers.withText(org.hamcrest.CoreMatchers.containsString(emoji.name))
            ))
        compose.onNodeWithContentDescription(target.getString(R.string.insert_photo)).performClick()
        val remove = compose.onNodeWithContentDescription(target.getString(R.string.desc_remove_image))
        compose.waitUntil(8_000) { remove.isDisplayed() }
        capture("reply-inline-image", Color.rgb(247, 245, 237), thumbnail = true)
        remove.performClick()
        val decor = compose.activity.window.decorView
        androidx.test.espresso.Espresso.onView(androidx.test.espresso.matcher.ViewMatchers.withId(R.id.edit_text))
            .perform(androidx.test.espresso.action.ViewActions.click())
        fun keyboardVisible() = compose.runOnIdle {
            androidx.core.view.ViewCompat.getRootWindowInsets(decor)
                ?.isVisible(androidx.core.view.WindowInsetsCompat.Type.ime()) == true
        }
        if (decor.resources.configuration.keyboard == android.content.res.Configuration.KEYBOARD_NOKEYS) {
            compose.waitUntil(5_000) { keyboardVisible() }
        }
        compose.onNodeWithContentDescription(target.getString(R.string.reply_close_composer)).performClick()
        compose.waitUntil(5_000) { !keyboardVisible() }
        scrolledReply.assertIsDisplayed()
        compose.onNodeWithText(recipientLabel).assertDoesNotExist()
    }

    @Test fun nestedPicturesOpenAtTheTappedReplyIndex() {
        val child = DiscussionSample.children[1]
        val reply = child.copy(content = child.content + listOf(
            PbContent(type = 3, src = Uri.fromFile(photo("trail-map")).toString(), bsize = "720,284"),
            PbContent(type = 20, src = Uri.fromFile(photo("trail-profile")).toString(), bsize = "720,284"),
        ))
        val preview = DiscussionSample.floor.copy(sub_post_list = SubPost(sub_post_list = listOf(reply))).subPosts.single()
        val expanded = SubPostItemData(reply)
        installContent {
            ProvideNavigator(EmptyDestinationsNavigator) {
                Surface(Modifier.fillMaxSize().statusBarsPadding()) {
                    Column {
                        PreviewReply(preview.subPost, preview.subPostContent, preview.renders, 10,
                            onUserClick = {}, onReplyClick = null, onOpenSubPosts = {}, onMenuCopyClick = null)
                        SubPostItem(expanded)
                    }
                }
            }
        }
        val photos = compose.onAllNodesWithContentDescription(target.getString(R.string.desc_image), useUnmergedTree = true)
        assertEquals(4, photos.fetchSemanticsNodes().size)
        photos[3].assertIsDisplayed()
        compose.waitForIdle()
        capture("nested-pictures", Color.rgb(36, 75, 71), thumbnail = true)
        photos[1].performTouchInput { click() }
        awaitForeground(target.packageName, "2 / 2")
        capture("nested-gallery-second", Color.rgb(36, 75, 71))
        androidx.test.espresso.Espresso.pressBack()
        photos[2].assertIsDisplayed().performTouchInput { click() }
        awaitForeground(target.packageName, "1 / 2")
        capture("nested-gallery-first", Color.rgb(247, 245, 237))
        androidx.test.espresso.Espresso.pressBack()
    }

    @Test fun openTwoPhotosAndSaveAndShareTheVisibleImage() {
        val sourceActivity = compose.activity
        val first = photo("trail-map")
        val second = photo("trail-profile")
        val items = listOf(first, second).mapIndexed { index, file ->
            val url = Uri.fromFile(file).toString()
            PicItem(file.nameWithoutExtension, index + 1, url, url, false, 0)
        }
        val sourceBackground = Color.rgb(239, 220, 250)
        installContent {
            Surface(Modifier.fillMaxSize(), color = androidx.compose.ui.graphics.Color(sourceBackground)) {
                Box(Modifier.fillMaxSize()) {
                    // The thumbnail opens the production, parcelled PhotoViewActivity.
                    NetworkImage(items.first().url, "步道路线图", Modifier.fillMaxWidth().height(180.dp),
                        photoViewData = PhotoViewData(picItems = items), skipNetworkCheck = true)
                }
            }
        }
        compose.onNodeWithContentDescription("步道路线图").performTouchInput { click() }
        awaitForeground(target.packageName, "1 / 2")
        compose.onNodeWithText("1 / 2").assertIsDisplayed()
        capture("gallery-first", Color.rgb(247, 245, 237))
        tapText("1 / 2")
        tapText("批量保存")
        awaitText("保存 2 张")
        tapText("第 2 张")
        awaitText("保存 1 张")
        capture("gallery-selection")
        tapText("取消")
        awaitForeground(target.packageName, "1 / 2")
        val metrics = target.resources.displayMetrics
        val x = metrics.widthPixels
        val y = metrics.heightPixels / 2
        val swipe = device.executeShellCommand("input swipe ${x * 4 / 5} $y ${x / 5} $y 340")
        android.os.ParcelFileDescriptor.AutoCloseInputStream(swipe).use { it.readBytes() }
        awaitText("2 / 2")
        capture("gallery-second", Color.rgb(36, 75, 71))

        val share = compose.onNodeWithContentDescription(target.getString(R.string.title_share_pic))
        val save = compose.onNodeWithContentDescription(target.getString(R.string.desc_download_pic))
        val shareBounds = share.fetchSemanticsNode().touchBoundsInRoot
        val saveBounds = save.fetchSemanticsNode().touchBoundsInRoot
        val screenHeight = checkNotNull(device.takeScreenshot()).let { frame -> frame.height.also { frame.recycle() } }
        val density = metrics.density
        for (button in listOf(shareBounds, saveBounds)) {
            assertTrue("Button touch width $button", button.width / density in 47f..51f)
            assertTrue("Button touch height $button", button.height / density in 47f..51f)
            assertTrue("Controls should sit near the bottom", button.top > screenHeight - 150 * density && button.bottom <= screenHeight)
        }
        assertTrue("Button targets overlap", shareBounds.right <= saveBounds.left + 1 && abs(shareBounds.top - saveBounds.top) <= 1)
        File(directory, "gallery-controls.tsv").writeText(
            "control\twidth_dp\theight_dp\tbottom_gap_dp\n" +
                "share\t${shareBounds.width / density}\t${shareBounds.height / density}\t${(screenHeight - shareBounds.bottom) / density}\n" +
                "save\t${saveBounds.width / density}\t${saveBounds.height / density}\t${(screenHeight - saveBounds.bottom) / density}\n"
        )

        val before = savedPhotos()
        save.performTouchInput { click() }
        compose.waitUntil(15_000) { (savedPhotos() - before).isNotEmpty() }
        val saved = (savedPhotos() - before).single()
        try {
            val expected = second.readBytes()
            assertEquals("image/png", target.contentResolver.getType(saved))
            assertArrayEquals(expected, target.contentResolver.openInputStream(saved)!!.use { it.readBytes() })

            val observed = AtomicReference<Intent>()
            val monitor = object : Instrumentation.ActivityMonitor() {
                override fun onStartActivity(intent: Intent): Instrumentation.ActivityResult? {
                    if (intent.action == Intent.ACTION_CHOOSER) observed.set(intent)
                    return null // Let Android launch the real chooser.
                }
            }
            instrumentation.addMonitor(monitor)
            try {
                share.performTouchInput { click() }
                compose.waitUntil(10_000) { observed.get() != null }
                val chooser = checkNotNull(observed.get())
                assertEquals(Intent.ACTION_CHOOSER, chooser.action)
                val send = checkNotNull(chooser.getParcelableExtra(Intent.EXTRA_INTENT, Intent::class.java))
                assertEquals(Intent.ACTION_SEND, send.action)
                assertEquals("image/png", send.type)
                assertTrue(send.flags and Intent.FLAG_GRANT_READ_URI_PERMISSION != 0)
                val stream = checkNotNull(send.getParcelableExtra(Intent.EXTRA_STREAM, Uri::class.java))
                assertEquals("content", stream.scheme)
                assertArrayEquals(expected, target.contentResolver.openInputStream(stream)!!.use { it.readBytes() })
                awaitForeground(checkNotNull(chooser.resolveActivity(target.packageManager)).packageName)
                capture("gallery-share", Color.rgb(36, 75, 71), preferChooserPreview = true)
            } finally {
                instrumentation.removeMonitor(monitor)
                instrumentation.sendKeyDownUpSync(KeyEvent.KEYCODE_BACK)
            }
            awaitForeground(target.packageName, "2 / 2")
            swipeOutOfGallery(x, y, sourceBackground)
            compose.waitUntil(20_000) {
                compose.runOnUiThread {
                    sourceActivity.lifecycle.currentState == Lifecycle.State.RESUMED && sourceActivity.hasWindowFocus()
                }
            }
            val thumbnail = compose.onNodeWithContentDescription("步道路线图")
            compose.waitUntil(15_000) { thumbnail.isDisplayed() }
            thumbnail.assertIsDisplayed()
        } finally {
            target.contentResolver.delete(saved, null, null)
        }
    }
}
