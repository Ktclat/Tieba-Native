package com.huanchengfly.tieba.post.ui.page.thread

import org.junit.Assert.assertEquals
import org.junit.Test

class ThreadFindTest {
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
