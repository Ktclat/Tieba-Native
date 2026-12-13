package com.huanchengfly.tieba.post.ui.page.subposts

import android.app.Application
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.click
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import com.huanchengfly.tieba.post.App
import com.huanchengfly.tieba.post.api.models.protos.PbContent
import com.huanchengfly.tieba.post.api.models.protos.Post
import com.huanchengfly.tieba.post.api.models.protos.SubPost
import com.huanchengfly.tieba.post.api.models.protos.subPosts
import com.huanchengfly.tieba.post.ui.common.PicContentRender
import com.huanchengfly.tieba.post.api.models.protos.SubPostList
import com.huanchengfly.tieba.post.api.models.protos.User
import com.huanchengfly.tieba.post.api.models.protos.renders
import com.huanchengfly.tieba.post.arch.wrapImmutable
import com.huanchengfly.tieba.post.ui.AppContextRule
import com.huanchengfly.tieba.post.ui.InTestDialogWindow
import com.huanchengfly.tieba.post.ui.common.TextContentRender
import com.huanchengfly.tieba.post.ui.common.theme.compose.TiebaLiteTheme
import com.huanchengfly.tieba.post.ui.common.theme.utils.ThemeUtils
import com.huanchengfly.tieba.post.ui.page.ProvideNavigator
import com.ramcosta.composedestinations.navigation.EmptyDestinationsNavigator
import kotlinx.collections.immutable.toImmutableList
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [28], application = Application::class, qualifiers = "zh-rCN-w320dp-h640dp-mdpi")
class SubPostRecipientActionsTest {
    @get:Rule(order = 0) val appContext = AppContextRule()
    @get:Rule(order = 1) val compose = createComposeRule()

    @Test
    fun separateRecipientKeepsSubsequentContentAndCopiesTheCompleteReply() {
        ThemeUtils.init(App.ThemeDelegate)
        val reply = SubPostList(
            id = 71,
            author = User(id = 12, name = "青禾"),
            content = listOf(
                PbContent(text = "回复 "),
                PbContent(type = 4, uid = 42, text = "@山月"),
                PbContent(text = "：傍晚再试试。"),
            ),
        )
        val renders = (reply.content.renders + TextContentRender("补一条记录。")).toImmutableList()
        val item = SubPostItemData(reply.wrapImmutable(), renders, blocked = false)
        val opened = mutableListOf<Long>()
        val copied = mutableListOf<String>()
        compose.setContent {
            InTestDialogWindow {
                TiebaLiteTheme {
                    ProvideNavigator(EmptyDestinationsNavigator) {
                        SubPostItem(item, onReplyClick = { opened += it.id }, onMenuCopyClick = { copied += it })
                    }
                }
            }
        }

        compose.onAllNodesWithText("@山月", substring = true, useUnmergedTree = true).assertCountEquals(1)
        compose.onNodeWithText("补一条记录。", useUnmergedTree = true).performTouchInput { click() }
        compose.onNodeWithText("傍晚再试试。", useUnmergedTree = true).performTouchInput { longClick() }
        compose.onNodeWithText("复制").performClick()
        compose.onNodeWithText("补一条记录。", useUnmergedTree = true).performTouchInput { longClick() }
        compose.onNodeWithText("选词屏蔽").performClick()
        val selection = compose.onNodeWithTag("comment-phrase-selection").fetchSemanticsNode()
        assertEquals("傍晚再试试。补一条记录。", selection.config[SemanticsProperties.EditableText].text)
        compose.onNodeWithText("取消").performClick()
        compose.runOnIdle {
            assertEquals(listOf(71L), opened)
            assertEquals(listOf("回复 @山月：傍晚再试试。\n补一条记录。"), copied)
        }
    }

    @Test fun previewWithOnlyCdnSourceOpensAndExpandedReplyUsesOriginal() {
        ThemeUtils.init(App.ThemeDelegate)
        val thumbnail = "https://example.org/preview.jpg"
        val full = "https://example.org/original.jpg"
        val image = PbContent(type = 3, cdnSrc = thumbnail, bsize = "560,355")
        val reply = SubPostList(id = 71, content = listOf(image))
        val preview = Post(sub_post_list = SubPost(sub_post_list = listOf(reply))).subPosts.single()
        val picture = preview.renders.single() as PicContentRender
        assertEquals(560, picture.width)
        assertEquals(355, picture.height)
        assertEquals(thumbnail, picture.picUrl)
        assertEquals(thumbnail, picture.photoViewData!!.picItems.single().originUrl)
        val expanded = SubPostItemData(reply.copy(content = listOf(image.copy(originSrc = full))))
        val detailed = expanded.subPostContentRenders.single() as PicContentRender
        assertEquals(full, detailed.photoViewData!!.picItems.single().originUrl)
    }

    @Test fun previewAndExpandedPicturesUseTheSameReplyLocalGallery() {
        ThemeUtils.init(App.ThemeDelegate)
        val reply = SubPostList(id = 71, content = listOf(
            PbContent(text = "回复 @山月：看图"),
            PbContent(type = 3, src = "https://example.org/s.jpg", originSrc = "https://example.org/o.jpg"),
            PbContent(text = "另一张"),
            PbContent(type = 20, src = "https://example.org/2.jpg"),
        ))
        val parent = Post(sub_post_list = SubPost(sub_post_list = listOf(reply)))
        val preview = parent.subPosts.single()
        val expanded = SubPostItemData(reply)
        assertEquals(preview.renders, expanded.subPostContentRenders)
        val pictures = preview.renders.filterIsInstance<PicContentRender>()
        assertEquals(2, pictures.size)
        val second = pictures.last().photoViewData!!
        assertEquals(1, second.index)
        assertEquals(null, second.data)
        assertEquals("https://example.org/o.jpg", second.picItems.first().originUrl)
        assertEquals(71L, second.picItems.last().postId)
        assertEquals("回复 @山月：看图[图片]另一张[图片]", preview.subPostContent.text)
    }
}
