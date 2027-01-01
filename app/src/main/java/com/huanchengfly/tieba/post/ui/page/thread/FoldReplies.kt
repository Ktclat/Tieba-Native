package com.huanchengfly.tieba.post.ui.page.thread

import com.huanchengfly.tieba.post.ui.common.TextContentRender

internal fun foldedReplies(posts: List<PostItemData>): Map<Long, String> = buildMap {
    val first = mutableMapOf<String, Long>()
    for (row in posts) {
        if (row.blocked) continue
        val id = row.post.get { id }
        val text = row.contentRenders.filterIsInstance<TextContentRender>().joinToString("") { it.text.text }.trim()
        if (text.length > 500) put(id, "长评论")
        else if (text.length >= 8 && row.contentRenders.all { it is TextContentRender }) {
            val earlier = first.getOrPut(text) { id }
            if (earlier != id) put(id, "重复评论")
        }
    }
}
