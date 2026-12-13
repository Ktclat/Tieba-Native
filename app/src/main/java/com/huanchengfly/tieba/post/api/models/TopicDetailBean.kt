package com.huanchengfly.tieba.post.api.models

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class TopicDetailBean(
    @SerialName("no") val errorCode: Int,
    val data: TopicDetailDataBean? = null,
)

@Serializable
data class TopicDetailDataBean(
    @SerialName("topic_info") val topicInfo: TopicInfoBean? = null,
    @SerialName("relate_forum") val relatedForums: List<TopicForumBean> = emptyList(),
    @SerialName("special_topic") val specialTopics: List<TopicSectionBean> = emptyList(),
    @SerialName("relate_thread") val relatedThreads: TopicThreadListBean = TopicThreadListBean(),
    @SerialName("has_more") val hasMore: Boolean = false,
)

@Serializable
data class TopicInfoBean(
    @SerialName("topic_name") val name: String = "",
    @SerialName("topic_desc") val description: String = "",
    @SerialName("discuss_num") val discussionCount: Long = 0,
    @SerialName("topic_image") val image: String = "",
    @SerialName("interaction_num_page") val interactions: Long? = null,
)

@Serializable
data class TopicForumBean(
    @SerialName("forum_name") val name: String = "",
    val avatar: String = "",
)

@Serializable
data class TopicSectionBean(
    val title: String = "",
    @SerialName("thread_list") val threads: List<TopicThreadBean> = emptyList(),
)

@Serializable
data class TopicThreadListBean(
    @SerialName("thread_list") val threads: List<TopicThreadEntryBean> = emptyList(),
)

@Serializable
data class TopicThreadEntryBean(
    @SerialName("thread_info") val thread: TopicThreadBean? = null,
)

@Serializable
data class TopicThreadBean(
    @SerialName("tid") val id: Long = 0,
    val title: String = "",
    @SerialName("forum_id") val forumId: Long = 0,
    @SerialName("first_post_id") val firstPostId: Long = 0,
    @SerialName("create_time") val time: Int = 0,
    @SerialName("forum_name") val forumName: String = "",
    @SerialName("abstract") val summary: String = "",
    @SerialName("reply_num") val replyCount: Long = 0,
    val author: TopicAuthorBean? = null,
    @SerialName("agree_num") val likes: Long = 0,
    val media: List<TopicMediaBean> = emptyList(),
    @SerialName("rich_abstract") val richAbstract: List<TopicContentBean> = emptyList(),
    @SerialName("avatar") val forumAvatar: String = "",
    @SerialName("share_num") val shares: Long = 0,
    @SerialName("user_agree") val userAgree: Int = 0,
)

@Serializable
data class TopicMediaBean(
    @SerialName("small_pic") val thumbnail: String = "",
    @SerialName("big_pic") val picture: String = "",
    @SerialName("water_pic") val watermark: String = "",
    val width: Int = 0,
    val height: Int = 0,
)

@Serializable
data class TopicAuthorBean(
    val id: Long = 0,
    val portrait: String = "",
    val name: String = "",
    @SerialName("name_show") val displayName: String = "",
)

@Serializable
data class TopicContentBean(
    val type: Int = 0,
    val text: String = "",
    val c: String = "",
)
