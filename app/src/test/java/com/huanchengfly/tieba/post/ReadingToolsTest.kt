package com.huanchengfly.tieba.post

import com.huanchengfly.tieba.post.api.models.protos.*
import com.huanchengfly.tieba.post.arch.wrapImmutable
import com.huanchengfly.tieba.post.models.ThreadHistoryInfoBean
import com.huanchengfly.tieba.post.repository.CloudChange
import com.huanchengfly.tieba.post.repository.form
import com.huanchengfly.tieba.post.repository.forumFeedback
import com.huanchengfly.tieba.post.repository.forumWireSort
import com.huanchengfly.tieba.post.ui.common.TextContentRender
import com.huanchengfly.tieba.post.ui.models.ThreadItemData
import com.huanchengfly.tieba.post.ui.models.prioritizeUnread
import com.huanchengfly.tieba.post.ui.models.readLabel
import com.huanchengfly.tieba.post.ui.page.photoview.PhotoViewItem
import com.huanchengfly.tieba.post.ui.page.photoview.batchPhotoUrls
import com.huanchengfly.tieba.post.ui.page.thread.PostItemData
import com.huanchengfly.tieba.post.ui.page.thread.foldedReplies
import com.huanchengfly.tieba.post.utils.LocalCrashes
import kotlinx.collections.immutable.persistentListOf
import org.junit.Assert.*
import org.junit.Test

class ReadingToolsTest {
    @Test fun cloudPageUsesWireFieldNumbers() {
        assertArrayEquals(byteArrayOf(24, 2, 32, 30), CloudForumQuery(pn = 2, rn = 30).encode())
        val page = CloudForumResponse.ADAPTER.decode(byteArrayOf(18, 9, 10, 5, 8, 42, 18, 1, 65, 16, 1)).data_!!
        assertEquals(CloudForum(forum_id = 42, forum_name = "A"), page.forum_list.single())
        assertEquals(1, page.has_more)
        assertEquals("""[{"tid":1,"dislike_ids":7,"fid":42,"click_time":123}]""", forumFeedback(42, 123))
    }

    @Test(expected = IllegalArgumentException::class)
    fun invalidForumCannotBeBlocked() { forumFeedback(0, 1) }

    @Test fun unblockUsesWebFormWithoutAppOrAccountFields() {
        val unblock = CloudChange.Forum(42, "本地测试", false)
        assertEquals(mapOf("cuid" to "-", "forum_id" to "42", "_client_type" to "20",
            "sign" to "f84b4155dd7eb8e80aeae33ca0a5f33e"), unblock.form(123))
        assertEquals(forumFeedback(42, 123), CloudChange.Forum(42, "测试", true).form(123)["dislike"])
        assertEquals("0", CloudChange.Privacy(42, 33, 55, false).form(123)["is_hide"])
    }

    @Test fun sharedLinkContainsOnlyTheTitleAndAddress() {
        val url = "https://tieba.baidu.com/p/123"
        assertEquals("「标题」\n$url", com.huanchengfly.tieba.post.utils.TiebaUtil.linkText(url, "标题"))
        assertEquals(url, com.huanchengfly.tieba.post.utils.TiebaUtil.linkText(url, ""))
    }

    @Test fun sortPreservesGoodAndTranslatesReply() {
        assertEquals(listOf(-1, 6, 1, 2, 3), (-1..3).map(::forumWireSort))
    }

    @Test fun readLabelsAndStableOrder() {
        val visit = ThreadHistoryInfoBean(floor = "2", replyCount = 3)
        assertEquals("读至 2 楼 · 新增 2 回复", visit.readLabel(5))
        assertEquals("读至 2 楼", visit.readLabel(1))
        assertEquals("已读", ThreadHistoryInfoBean().readLabel(9))
        val rows = (1L..5L).map {
            ThreadItemData(ThreadInfo(id = it, replyNum = it.toInt()).wrapImmutable(), blocked = false, hidden = false)
        }
        val sorted = prioritizeUnread(rows, mapOf(1L to visit, 3L to visit, 4L to visit))
        assertEquals(listOf(2L, 4L, 5L, 1L, 3L), sorted.map { it.thread.get { id } })
    }

    @Test fun onlyFoldLaterVisibleDuplicatesAndLongText() {
        fun row(id: Long, text: String) = PostItemData(Post(id = id).wrapImmutable(), id == 1L,
            persistentListOf(TextContentRender(text)), persistentListOf())
        val rows = listOf(row(1,"12345678"), row(2,"12345678"), row(3,"12345678 "),
            row(4,"好"), row(5,"好"), row(6,"a".repeat(501)))
        assertEquals(mapOf(3L to "重复评论", 6L to "长评论"), foldedReplies(rows))
    }

    @Test fun batchSkipsBlanksAndDuplicates() {
        val photos = listOf("a", " ", "b", "a").mapIndexed { i, url -> PhotoViewItem("$i", url, null, i) }
        assertEquals(listOf("a", "b"), batchPhotoUrls(photos))
    }

    @Test fun crashCopyOmitsMessagesAcrossCauses() {
        val report = LocalCrashes.report(IllegalStateException("secret", Exception("secret2")), 35, 1)
        assertTrue(report.contains("IllegalStateException"))
        assertFalse(report.contains("secret"))
    }
}
