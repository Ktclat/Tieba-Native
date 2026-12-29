package com.huanchengfly.tieba.post.ui.page.thread

import org.junit.Assert.assertEquals
import org.junit.Test

class ThreadFindTest {
    @Test fun continueReadingFindsNextFloorInEitherOrderWithoutJumpingAcrossGaps() {
        val last = ThreadFindEntry(41, 11, "已读")
        val next = ThreadFindEntry(42, 12, "下一层")
        val nested = next.copy(nestedId = 7)
        val later = ThreadFindEntry(46, 16, "稍后")
        assertEquals(next, nextReadingEntry(listOf(later, nested, next, last), 41, 11))
        assertEquals(next, nextReadingEntry(listOf(next), 41, 11))
        assertEquals(last, nextReadingEntry(listOf(last, later), 41, 11))
        assertEquals(null, nextReadingEntry(listOf(later), 41, 11))
    }

    @Test fun floorSyntaxTargetsParentAndWordsAlsoMatchNestedReplies() {
        val parent = ThreadFindEntry(postId = 42, floor = 12, body = "顶层内容")
        val child = ThreadFindEntry(postId = 42, floor = 12, body = "Reply to A+B", nestedId = 77)
        val entries = listOf(parent, child)
        for (query in listOf("12", "#12", "12楼", "第 12 楼")) {
            assertEquals(listOf(parent), findThreadEntries(entries, query))
        }
        assertEquals(listOf(child), findThreadEntries(entries, "a+b"))
        assertEquals(emptyList<ThreadFindEntry>(), findThreadEntries(entries, " "))
    }
}
