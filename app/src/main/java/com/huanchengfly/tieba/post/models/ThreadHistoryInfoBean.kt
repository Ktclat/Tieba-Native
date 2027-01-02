package com.huanchengfly.tieba.post.models

import kotlinx.serialization.Serializable

@Serializable
data class ThreadHistoryInfoBean(
    val isSeeLz: Boolean = false,
    val pid: String? = null,
    val forumName: String? = null,
    val floor: String? = null,
    val replyCount: Int? = null,
    @Transient val visitedAt: Long = 0,
) : BaseBean()