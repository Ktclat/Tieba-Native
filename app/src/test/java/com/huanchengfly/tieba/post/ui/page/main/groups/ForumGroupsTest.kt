package com.huanchengfly.tieba.post.ui.page.main.groups

import com.huanchengfly.tieba.post.api.models.protos.ThreadInfo
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ForumGroupsTest {
    @Test fun onlyOtherGroupsCollideWithTrimmedNames() {
        val groups = listOf(ForumGroup("one", "Android"), ForumGroup("two", "户外"))
        assertFalse(ForumGroups.validName(" android ", null, groups))
        assertTrue(ForumGroups.validName(" android ", "one", groups))
        assertFalse(ForumGroups.validName("  ", null, groups))
    }

    @Test fun groupFeedSortsByPublicationAndDeduplicatesOverlappingPages() {
        val newest = ThreadInfo(threadId = 20, createTime = 52, lastTimeInt = 54)
        val bumped = ThreadInfo(threadId = 40, createTime = 42, lastTimeInt = 61)
        val other = ThreadInfo(threadId = 30, createTime = 52)
        assertEquals(listOf(other, newest, bumped), orderedGroupThreads(listOf(bumped, newest, other, bumped)))
    }
}
