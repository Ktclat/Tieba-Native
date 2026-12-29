package com.huanchengfly.tieba.post.ui

import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.ComponentName
import android.content.Intent
import android.content.pm.LauncherApps
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.net.Uri
import android.os.Process
import androidx.core.app.NotificationCompat
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.click
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasScrollToIndexAction
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isEnabled
import androidx.compose.ui.test.isOff
import androidx.compose.ui.test.isOn
import androidx.compose.ui.test.isSelected
import androidx.compose.ui.test.junit4.ComposeContentTestRule
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performImeAction
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.test.performTouchInput
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.huanchengfly.tieba.post.MainActivityV2
import com.huanchengfly.tieba.post.R
import com.huanchengfly.tieba.post.dataStore
import com.huanchengfly.tieba.post.ui.page.main.MainNavigationPreferences
import com.huanchengfly.tieba.post.ui.page.thread.tabs.ThreadTabsLayoutKey
import com.huanchengfly.tieba.post.utils.AppIconAppearance
import com.huanchengfly.tieba.post.utils.AppIconUtil
import com.huanchengfly.tieba.post.utils.LauncherIcons
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import java.io.File
import kotlin.math.abs
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TestWatcher
import org.junit.runner.Description
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class PixelSearchNavigationTest {
    @get:Rule(order = 0) val compose = createAndroidComposeRule<MainActivityV2>()
    @get:Rule(order = 1) val failureScreen = object : TestWatcher() {
        override fun failed(e: Throwable, description: Description) {
            runCatching { compose.capturePhoneReview("unexpected-${description.methodName}") }
        }
    }

    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private val context get() = instrumentation.targetContext
    private val density get() = context.resources.displayMetrics.density
    private val selectable = SemanticsMatcher.keyIsDefined(SemanticsProperties.Selected)
    private val back get() = context.getString(R.string.button_back)

    private fun await(matcher: SemanticsMatcher) {
        // Deep links can temporarily leave no Compose root while activities switch.
        compose.waitUntil(15_000) {
            compose.onAllNodes(matcher).fetchSemanticsNodes(atLeastOneRootRequired = false).isNotEmpty()
        }
    }

    private fun click(matcher: SemanticsMatcher) {
        await(matcher)
        compose.onNode(matcher).assertIsDisplayed().performTouchInput { click() }
    }

    private fun clickTab(label: String) {
        val tab = hasText(label) and selectable and hasClickAction()
        click(tab)
        compose.onNode(tab).assertIsSelected()
    }

    @Test fun editAndSubmitChineseFromTheTopRightSearchButton() {
        await(hasText("热榜"))
        val searchAction = hasContentDescription(context.getString(R.string.title_search)) and hasClickAction()
        val button = compose.onNode(searchAction).assertIsDisplayed().fetchSemanticsNode().boundsInRoot
        assertTrue("Search entry must be in the top-right corner", button.center.x > context.resources.displayMetrics.widthPixels * .75f && button.top < 100 * density)
        click(searchAction)

        val input = compose.onNode(hasSetTextAction())
        await(hasSetTextAction())
        val hint = context.getString(R.string.hint_search)
        val placeholder = compose.onNodeWithText(hint, useUnmergedTree = true).assertIsDisplayed()
        val layouts = mutableListOf<TextLayoutResult>()
        placeholder.performSemanticsAction(SemanticsActions.GetTextLayoutResult) { it(layouts) }
        val layout = layouts.single()
        assertFalse(layout.didOverflowHeight)
        assertFalse(layout.isLineEllipsized(0))
        assertEquals(hint.length, layout.getLineEnd(0, visibleEnd = true))
        assertTrue("Last character must fit in the hint bounds", layout.getLineRight(0) <= layout.size.width)
        val field = input.fetchSemanticsNode().boundsInRoot
        assertTrue("Search field is shorter than 56dp: $field", field.height >= 56 * density - 1)
        compose.capturePhoneReview("search-empty")

        val query = "北京周末徒步路线与公共交通换乘攻略"
        input.performTouchInput { click() }
        input.performTextInput(query)
        fun value() = input.fetchSemanticsNode().config[SemanticsProperties.EditableText].text
        compose.waitUntil(10_000) { value() == query }
        compose.capturePhoneReview("search-chinese")
        click(hasContentDescription(context.getString(R.string.button_clear)))
        compose.waitUntil(10_000) { value().isEmpty() }
        compose.onNodeWithText(hint, useUnmergedTree = true).assertIsDisplayed()
        input.performTextInput(query)
        input.performImeAction()
        val resultTab = hasText(context.getString(R.string.title_search_thread)) and selectable
        await(resultTab)
        compose.onNode(resultTab).assertIsDisplayed()
        assertEquals(query, value())
        click(hasContentDescription(back))
        compose.waitUntil(10_000) { value().isEmpty() }
        click(hasContentDescription(back))
        await(hasText("热榜"))
    }

    @Test fun saveReopenAndClearIndependentLocalBlockRules() {
        val forum = context.getString(R.string.block_rules_forum)
        val user = context.getString(R.string.block_rules_user)
        val comment = context.getString(R.string.block_rules_comment)
        val rules = mapOf(
            forum to "^(摄影|数码)$\n^游戏",
            user to "^推广号[0-9]+$",
            comment to "加群|代练\n免邮",
        )
        val field = hasTestTag("rule-editor") and hasSetTextAction()
        val input = compose.onNode(field)
        val save = hasText(context.getString(R.string.block_rules_save)) and hasClickAction()
        val blockedForum = hasText(context.getString(R.string.tip_locally_blocked_forum))
        fun visitForum() {
            val uri = Uri.parse("com.baidu.tieba://unidispatch/frs").buildUpon()
                .appendQueryParameter("kw", "摄影").build()
            compose.activityRule.scenario.onActivity { activity ->
                activity.startActivity(Intent(Intent.ACTION_VIEW, uri).setPackage(activity.packageName))
            }
        }
        fun openEditor(label: String) {
            click(hasText(label) and hasClickAction())
            await(field)
        }
        fun waitForSettings() {
            compose.waitUntil(10_000) { compose.onAllNodes(field).fetchSemanticsNodes().isEmpty() }
            await(hasText(forum) and hasClickAction())
        }
        fun expectInput(text: String) {
            compose.waitUntil(10_000) {
                input.fetchSemanticsNode().config[SemanticsProperties.EditableText].text == text
            }
        }

        await(hasText("热榜"))
        clickTab("我")
        click(hasText("设置") and hasClickAction())
        click(hasText(context.getString(R.string.title_block_settings)) and hasClickAction())
        for ((label, expression) in rules) {
            openEditor(label)
            expectInput("")
            input.performTextReplacement(expression)
            click(save and isEnabled())
            waitForSettings()
        }
        compose.capturePhoneReview("local-block-settings")
        visitForum()
        await(blockedForum)
        compose.onNode(blockedForum).assertIsDisplayed()
        compose.capturePhoneReview("local-block-forum")
        click(hasContentDescription(back))
        waitForSettings()

        openEditor(comment)
        expectInput(rules.getValue(comment))
        compose.capturePhoneReview("local-block-comment")
        input.performTextReplacement("加群\n[")
        await(hasText("第 2 行的正则有误", substring = true))
        compose.onNode(save).assertIsNotEnabled()
        compose.capturePhoneReview("local-block-invalid")
        click(hasContentDescription(back))
        waitForSettings()

        for ((label, expression) in rules) {
            openEditor(label)
            expectInput(expression)
            input.performTextReplacement("")
            click(save and isEnabled())
            waitForSettings()
        }
        openEditor(comment)
        expectInput("")
        click(hasContentDescription(back))
        waitForSettings()
        visitForum()
        await(hasText(context.getString(R.string.button_retry)))
        compose.onNodeWithText(context.getString(R.string.title_forum, "摄影")).assertIsDisplayed()
        compose.onNode(blockedForum).assertDoesNotExist()
    }

    @Test fun chooseSavedTabLayoutAndVisibleBottomDestinations() {
        val manager = context.getSystemService(NotificationManager::class.java)
        if (android.os.Build.VERSION.SDK_INT >= 33 && !manager.areNotificationsEnabled()) {
            instrumentation.uiAutomation.grantRuntimePermission(
                context.packageName, android.Manifest.permission.POST_NOTIFICATIONS,
            )
        }
        val store = context.dataStore
        val original = runBlocking { store.data.first() }
        val launcherPref = stringPreferencesKey(AppIconUtil.PREF_KEY_APP_ICON)
        try {
            checkTabAndNavigationSettings()
        } finally {
            runBlocking {
                store.edit { prefs ->
                    val destinations = original[MainNavigationPreferences.key]
                    val layout = original[ThreadTabsLayoutKey]
                    if (destinations == null) prefs.remove(MainNavigationPreferences.key) else prefs[MainNavigationPreferences.key] = destinations
                    if (layout == null) prefs.remove(ThreadTabsLayoutKey) else prefs[ThreadTabsLayoutKey] = layout
                    val icon = original[launcherPref]
                    if (icon == null) prefs.remove(launcherPref) else prefs[launcherPref] = icon
                }
            }
            AppIconUtil.setIcon(original[launcherPref] ?: LauncherIcons.DEFAULT_ICON)
            manager.cancel(9051)
            manager.deleteNotificationChannel("icon_review")
        }
    }

    private fun checkTabAndNavigationSettings() {
        val layoutTitle = context.getString(R.string.thread_tabs_layout_title)
        val grid = hasText(context.getString(R.string.thread_tabs_layout_grid)) and selectable
        val stacked = hasText(context.getString(R.string.thread_tabs_layout_stack)) and selectable
        val navigationTitle = context.getString(R.string.title_visible_main_tabs)
        val confirm = hasText(context.getString(R.string.button_sure_default)) and hasClickAction()
        val optional = listOf("首页", "进吧", "消息")
        val toggle = SemanticsMatcher.keyIsDefined(SemanticsProperties.ToggleableState)
        fun openPersonalization() {
            clickTab("我")
            click(hasText("设置") and hasClickAction())
            click(hasText("个性化") and hasClickAction())
            await(hasText("字体大小"))
        }
        fun openRow(title: String) {
            val row = hasText(title) and hasClickAction()
            compose.onNode(hasScrollToIndexAction()).performScrollToNode(row)
            click(row)
        }
        fun leaveSettings() {
            click(hasContentDescription(back))
            await(hasText("使用习惯"))
            click(hasContentDescription(back))
            await(hasText("请先登录"))
        }

        await(hasText("推荐") and isSelected())
        openPersonalization()
        val iconsTitle = context.getString(R.string.settings_app_icon)
        val classicChoice = hasText("旧图标") and selectable and hasClickAction()
        val newChoice = hasText("新图标") and selectable and hasClickAction()
        val launcher = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER).setPackage(context.packageName)
        fun waitForLauncher(alias: String) {
            compose.waitUntil(10_000) {
                context.packageManager.queryIntentActivities(launcher, 0).map { it.activityInfo.name } == listOf(alias)
            }
        }
        val staleIcons = listOf(LauncherIcons.OLD_ICON, "com.huanchengfly.tieba.post.MainActivityIconProject")
            .map { ComponentName(context, it) }
        staleIcons.forEach {
            context.packageManager.setComponentEnabledSetting(
                it, PackageManager.COMPONENT_ENABLED_STATE_ENABLED, PackageManager.DONT_KILL_APP,
            )
        }
        val notifications = context.getSystemService(NotificationManager::class.java)
        val testChannel = "icon_review"
        val testId = 9051
        notifications.createNotificationChannel(NotificationChannel(testChannel, "图标检查", NotificationManager.IMPORTANCE_LOW))
        val notification = NotificationCompat.Builder(context, testChannel).setContentTitle("图标检查")
        AppIconUtil.notificationBranding(context, notification)
        notifications.notify(testId, notification.build())
        fun waitForNotificationIcon(appearance: AppIconAppearance) {
            compose.waitUntil(8_000) {
                notifications.activeNotifications.any {
                    it.id == testId && it.notification.smallIcon.resId == appearance.statusIcon &&
                        it.notification.getLargeIcon() == null
                }
            }
        }
        waitForNotificationIcon(AppIconAppearance.New)
        openRow(iconsTitle)
        click(classicChoice)
        waitForLauncher(LauncherIcons.PROJECT_LAUNCHER_ALIAS)
        waitForNotificationIcon(AppIconAppearance.Classic)
        val activity = ComponentName(context, MainActivityV2::class.java)
        assertTrue(context.packageManager.getActivityInfo(activity, 0).enabled)
        staleIcons.forEach {
            assertEquals(
                PackageManager.COMPONENT_ENABLED_STATE_DISABLED,
                context.packageManager.getComponentEnabledSetting(it),
            )
        }

        val launchers = context.getSystemService(LauncherApps::class.java)
        val projectLauncher = launchers.getActivityList(context.packageName, Process.myUserHandle()).single()
        assertEquals(LauncherIcons.PROJECT_LAUNCHER_ALIAS, projectLauncher.componentName.className)
        val icon = projectLauncher.getIcon(context.resources.displayMetrics.densityDpi)
        val bitmap = Bitmap.createBitmap(108, 108, Bitmap.Config.ARGB_8888)
        try {
            icon.setBounds(0, 0, bitmap.width, bitmap.height)
            icon.draw(Canvas(bitmap))
            val pixels = IntArray(bitmap.width * bitmap.height)
            bitmap.getPixels(pixels, 0, bitmap.width, 0, 0, bitmap.width, bitmap.height)
            assertTrue("Project icon blue is missing", pixels.count { it == Color.rgb(49, 95, 201) } > 100)
            assertTrue("Project icon face is missing", pixels.count { it == Color.rgb(240, 243, 252) } > 100)
        } finally {
            bitmap.recycle()
        }
        openRow(iconsTitle)
        await(classicChoice and isSelected())
        compose.capturePhoneReview("launcher-classic-selected")
        click(hasText("新图标（反色）") and selectable and hasClickAction())
        waitForLauncher(LauncherIcons.NEW_ICON_INVERT)
        waitForNotificationIcon(AppIconAppearance.Inverted)
        openRow(iconsTitle)
        click(newChoice)
        waitForLauncher(LauncherIcons.DEFAULT_LAUNCHER_ALIAS)
        waitForNotificationIcon(AppIconAppearance.New)
        openRow(layoutTitle)
        await(grid and isSelected())
        click(stacked)
        openRow(layoutTitle)
        await(stacked and isSelected())
        compose.capturePhoneReview("thread-tabs-layout-setting")
        click(grid)

        openRow(navigationTitle)
        for (label in optional) {
            val choice = hasText(label) and toggle
            await(choice and isOn())
            click(choice)
            await(choice and isOff())
        }
        compose.capturePhoneReview("navigation-destinations-setting")
        click(confirm)
        leaveSettings()
        for (label in optional) compose.onNode(hasText(label) and selectable).assertDoesNotExist()
        compose.onNode(hasText("我") and selectable).assertIsSelected()
        compose.capturePhoneReview("navigation-profile-only")

        openPersonalization()
        openRow(navigationTitle)
        for (label in optional) {
            val choice = hasText(label) and toggle
            await(choice and isOff())
            click(choice)
            await(choice and isOn())
        }
        click(confirm)
        leaveSettings()
        clickTab("进吧")
        await(hasText("随便看看"))
        clickTab("消息")
        await(hasText("登录后查看消息"))
        await(hasText("聊天频道"))
        await(hasText("回复我的"))
        await(hasText("提到我的"))
        click(hasContentDescription(context.getString(R.string.open_my_profile)) and hasClickAction())
        compose.onNode(hasText("我") and selectable).assertIsSelected()
        clickTab("首页")
        await(hasText("热榜"))
    }

    @Test fun switchBetweenStandardAndFloatingNavigationInSettings() {
        val toggleTitle = context.getString(R.string.title_floating_navigation_bar)
        val toggle = hasText(toggleTitle) and SemanticsMatcher.keyIsDefined(SemanticsProperties.ToggleableState)
        fun openPreference() {
            clickTab("我")
            click(hasText("设置") and hasClickAction())
            click(hasText("个性化") and hasClickAction())
            await(hasText("字体大小"))
            compose.onNode(hasScrollToIndexAction()).performScrollToNode(toggle)
            compose.onNode(toggle).assertIsDisplayed()
        }
        fun returnHome() {
            click(hasContentDescription(back))
            await(hasText("使用习惯"))
            click(hasContentDescription(back))
            await(hasText("请先登录"))
            clickTab("首页")
            await(hasText("热榜"))
        }
        fun bounds(label: String) = compose.onNode(hasText(label) and selectable).fetchSemanticsNode().boundsInRoot

        await(hasText("热榜"))
        val standardFirst = bounds("首页")
        val standardLast = bounds("我")
        compose.capturePhoneReview("navigation-standard")
        openPreference()
        compose.onNode(toggle).assertIsOff()
        click(toggle)
        compose.onNode(toggle).assertIsOn()
        compose.capturePhoneReview("navigation-setting")
        returnHome()

        val floatingFirst = bounds("首页")
        val floatingLast = bounds("我")
        assertTrue("Floating navigation needs margins on both sides",
            floatingFirst.left > standardFirst.left + 8 * density && floatingLast.right < standardLast.right - 8 * density)
        assertTrue("Floating navigation must be centered",
            abs((floatingFirst.left + floatingLast.right) - (standardFirst.left + standardLast.right)) < 4 * density)
        assertTrue("Floating navigation must clear the system navigation area",
            floatingFirst.bottom < standardFirst.bottom - 8 * density)
        compose.capturePhoneReview("navigation-floating-home")
        val start = compose.onNode(hasText("进吧") and selectable)
        val dx = bounds("消息").center.x - bounds("进吧").center.x
        start.performTouchInput {
            down(center)
            advanceEventTime(650L)
            moveTo(center + Offset(dx, 0f))
        }
        compose.onNode(hasText("消息") and selectable).assertIsSelected()
        compose.onNodeWithText("热榜").assertIsDisplayed()
        compose.capturePhoneReview("navigation-floating-scrub")
        start.performTouchInput { up() }
        await(hasText("登录后查看消息"))
        clickTab("进吧")
        await(hasText("随便看看"))
        compose.capturePhoneReview("navigation-floating-explore")
        clickTab("消息")
        await(hasText("登录后查看消息"))
        clickTab("我")
        await(hasText("请先登录"))
        compose.capturePhoneReview("navigation-floating-profile")
        openPreference()
        click(toggle)
        compose.onNode(toggle).assertIsOff()
        returnHome()
        assertEquals(standardFirst.left, bounds("首页").left, 1f)
    }
}


internal fun ComposeContentTestRule.capturePhoneReview(name: String): File {
    waitForIdle()
    val instrumentation = InstrumentationRegistry.getInstrumentation()
    val directory = File(instrumentation.targetContext.filesDir, "phone-review").apply { mkdirs() }
    val raw = checkNotNull(instrumentation.uiAutomation.takeScreenshot())
    val image = if (raw.config == Bitmap.Config.HARDWARE) {
        raw.copy(Bitmap.Config.ARGB_8888, false).also { raw.recycle() }
    } else raw
    val target = File(directory, "$name.png")
    try {
        target.outputStream().use { check(image.compress(Bitmap.CompressFormat.PNG, 100, it)) }
    } finally {
        image.recycle()
    }
    return target
}
