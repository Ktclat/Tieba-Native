package com.huanchengfly.tieba.post

import com.huanchengfly.tieba.post.api.models.protos.ThreadInfo
import com.huanchengfly.tieba.post.api.retrofit.interceptors.readServerError
import com.huanchengfly.tieba.post.arch.wrapImmutable
import com.huanchengfly.tieba.post.models.ThreadHistoryInfoBean
import com.huanchengfly.tieba.post.ui.models.*
import com.huanchengfly.tieba.post.ui.page.threadstore.exampleFavorite
import com.huanchengfly.tieba.post.ui.page.threadstore.FavoriteReadingPosition
import com.huanchengfly.tieba.post.ui.page.threadstore.hasTrackedUpdate
import com.huanchengfly.tieba.post.ui.widgets.compose.transientImageFailure
import okio.Buffer
import org.junit.Assert.*
import org.junit.Test

class FeedPolicyTest {
    private val now = 1760000000000L
    private val day = 86400000L

    @Test fun oldPostThresholdUsesSecondsAndExemptsPins() {
        val old = ThreadInfo(createTime = ((now - 30 * day) / 1000).toInt())
        assertTrue(old.oldPost(30, now))
        assertFalse(old.oldPost(30, now - 1))
        assertFalse(old.oldPost(0, now))
        assertFalse(old.copy(isTop = 1).oldPost(30, now))
        assertFalse(ThreadInfo().oldPost(30, now))
    }

    @Test fun hideReadDoesNotDropUpdatesOrTheCurrentlyOpenedItem() {
        val visit = ThreadHistoryInfoBean(replyCount = 8, visitedAt = now - day)
        assertTrue(visit.suppress(7, now, 8))
        assertFalse(visit.suppress(7, now, 9))
        assertFalse(visit.suppress(1, now, 8))
        assertFalse(visit.suppress(0, now, 8))
        assertFalse(visit.copy(visitedAt = now + 1).suppress(7, now, 8))
        assertFalse(visit.copy(replyCount = null).suppress(7, now, 8))
    }

    @Test fun secondaryIdsStayDistinctAcrossRefresh() {
        fun row(id: Long, alternate: Long) = ThreadItemData(
            ThreadInfo(id = id, threadId = alternate).wrapImmutable(), blocked = false, hidden = false)
        val rows = listOf(row(0, 4), row(0, 5), row(4, 0)).distinctById()
        assertEquals(listOf(4L, 5L), rows.map { it.thread.get { feedId } })
    }

    @Test fun trackingExcludesDeletedAndReadUpdates() {
        assertFalse(exampleFavorite.hasTrackedUpdate(null, null))
        assertFalse(exampleFavorite.hasTrackedUpdate(150, null))
        assertTrue(exampleFavorite.hasTrackedUpdate(149, null))
        assertFalse(exampleFavorite.hasTrackedUpdate(149, FavoriteReadingPosition(150, 20, false)))
        assertFalse(exampleFavorite.copy(isDeleted = "1").hasTrackedUpdate(149, null))
    }

    @Test fun onlyRetryTransientImageErrors() {
        assertTrue(transientImageFailure(Exception(java.net.SocketTimeoutException())))
        assertFalse(transientImageFailure(java.io.FileNotFoundException()))
        assertFalse(transientImageFailure(IllegalArgumentException()))
    }

    @Test fun peekPreservesPayloadAndFindsOutOfOrderError() {
        val data = Buffer().write(byteArrayOf(18, 3, 1, 2, 3, 10, 2, 8, 42))
        val bytes = data.snapshot()
        assertEquals(42, readServerError(data.peek())?.error_code)
        assertEquals(bytes, data.snapshot())
        assertNull(readServerError(Buffer().write(byteArrayOf(18, 1, 0))))
        assertEquals(0, readServerError(Buffer().write(byteArrayOf(10, 0)))?.error_code)
    }
}
