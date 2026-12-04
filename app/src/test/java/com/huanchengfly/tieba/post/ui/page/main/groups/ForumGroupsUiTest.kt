package com.huanchengfly.tieba.post.ui.page.main.groups

import android.app.Application
import android.view.View
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isToggleable
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextReplacement
import com.huanchengfly.tieba.post.ui.AppContextRule
import com.huanchengfly.tieba.post.ui.captureReviewImage
import com.huanchengfly.tieba.post.ui.common.theme.compose.TiebaLiteTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [28], application = Application::class, qualifiers = "zh-rCN-w411dp-h923dp-mdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class ForumGroupsUiTest {
    @get:Rule(order = 0) val appContext = AppContextRule()
    @get:Rule(order = 1) val compose = createComposeRule()

    @Test fun searchAndSelectForumsBeforeSavingAGroup() {
        val forum = GroupForum(41, "安卓")
        var saved: Pair<String, List<GroupForum>>? = null
        lateinit var host: View
        compose.setContent {
            val view = LocalView.current
            SideEffect { host = view }
            TiebaLiteTheme {
                var editing by remember { mutableStateOf(false) }
                if (!editing) {
                    ForumGroupsScreen(emptyList(), onCreate = { editing = true }, onEdit = {}, onDismiss = {})
                } else {
                    ForumGroupEditor(
                        groups = emptyList(), available = listOf(forum, GroupForum(25, "摄影")), group = null,
                        onDismiss = { editing = false },
                        onSave = { name, members -> saved = name to members },
                        onDelete = null,
                    )
                }
            }
        }
        compose.captureReviewImage(host, "forum-group-manager-phone.png")
        compose.onNodeWithContentDescription("新建吧组").performClick()
        compose.onNodeWithText("分组名称").performTextReplacement("数码")
        compose.onNodeWithText("搜索关注的吧").performTextReplacement("安卓")
        val match = compose.onNode(hasText("安卓") and isToggleable())
        match.assertIsDisplayed()
        compose.onNodeWithText("摄影").assertDoesNotExist()
        match.performClick()
        compose.captureReviewImage(host, "forum-group-editor-phone.png")
        compose.onNodeWithText("保存").performClick()
        compose.runOnIdle { assertEquals("数码" to listOf(forum), saved) }
    }
}
