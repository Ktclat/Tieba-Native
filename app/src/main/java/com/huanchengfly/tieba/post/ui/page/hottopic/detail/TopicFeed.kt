package com.huanchengfly.tieba.post.ui.page.hottopic.detail

import com.huanchengfly.tieba.post.api.models.TopicThreadBean
import com.huanchengfly.tieba.post.api.models.protos.Agree
import com.huanchengfly.tieba.post.api.models.protos.Media
import com.huanchengfly.tieba.post.api.models.protos.PbContent
import com.huanchengfly.tieba.post.api.models.protos.SimpleForum
import com.huanchengfly.tieba.post.api.models.protos.ThreadInfo
import com.huanchengfly.tieba.post.api.models.protos.User

internal fun TopicThreadBean.asFeedThread(agreed: Boolean = userAgree == 1): ThreadInfo {
    val description = richAbstract.filter {
        it.text.isNotBlank() && (it.type == 0 || it.type == 2 && it.c.isNotBlank())
    }
        .map { PbContent(type = it.type, text = it.text, c = it.c) }
        .ifEmpty { listOfNotNull(summary.takeIf(String::isNotBlank)?.let { PbContent(text = it) }) }
    val voteCount = (likes + when {
        agreed && userAgree != 1 -> 1
        !agreed && userAgree == 1 -> -1
        else -> 0
    }).coerceAtLeast(0)
    return ThreadInfo(
        id = id,
        threadId = id,
        title = title,
        lastTimeInt = time,
        replyNum = replyCount.coerceIn(0, Int.MAX_VALUE.toLong()).toInt(),
        agree = Agree(hasAgree = if (agreed) 1 else 0, agreeNum = voteCount, diffAgreeNum = voteCount),
        agreeNum = voteCount.coerceAtMost(Int.MAX_VALUE.toLong()).toInt(),
        shareNum = shares,
        author = author?.let { User(id = it.id, name = it.name, nameShow = it.displayName.ifBlank { it.name }, portrait = it.portrait) },
        forumName = forumName,
        forumId = forumId,
        forumInfo = SimpleForum(id = forumId, name = forumName, avatar = forumAvatar),
        richAbstract = description,
        media = media.mapNotNull { image ->
            val original = image.picture.ifBlank { image.watermark }.ifBlank { image.thumbnail }
            if (original.isBlank()) return@mapNotNull null
            val preview = image.thumbnail.ifBlank { original }
            Media(
                type = 3,
                srcPic = preview,
                bigPic = preview,
                originPic = original,
                showOriginalBtn = if (original != preview) 1 else 0,
                width = image.width.coerceAtLeast(1),
                height = image.height.coerceAtLeast(1),
                postId = firstPostId,
            )
        },
    )
}
