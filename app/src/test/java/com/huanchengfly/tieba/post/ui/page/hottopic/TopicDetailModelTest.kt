package com.huanchengfly.tieba.post.ui.page.hottopic

import com.huanchengfly.tieba.post.api.models.TopicDetailBean
import com.huanchengfly.tieba.post.ui.page.hottopic.detail.asFeedThread
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Test

class TopicDetailModelTest {
    @Test fun acceptsThePublicResponseWithoutOptionalSectionsAndWithNumericCounts() {
        val detail = Json {
            ignoreUnknownKeys = true
            isLenient = true
            coerceInputValues = true
        }
            .decodeFromString<TopicDetailBean>("""
                {
                  "no":0,"error":"success",
                  "data":{
                    "topic_info":{"topic_id":"230","topic_name":"徒步","discuss_num":128},
                    "relate_forum":[{"forum_name":"徒步"}],
                    "relate_thread":{"thread_list":[{"feed_id":"73","thread_info":{"tid":90,"reply_num":32}}]},
                    "has_more":true
                  }
                }
            """.trimIndent()).data!!

        assertEquals(128L, detail.topicInfo?.discussionCount)
        assertEquals("徒步", detail.relatedForums.single().name)
        assertEquals(90L, detail.relatedThreads.threads.single().thread?.id)
        assertEquals(emptyList<String>(), detail.specialTopics)
    }

    @Test fun topicPostsPopulateTheSameFeedMediaAndActionsAsHome() {
        val json = Json { ignoreUnknownKeys = true; isLenient = true }
        val detail = json.decodeFromString<TopicDetailBean>("""
            {"no":0,"data":{"relate_thread":{"thread_list":[{"thread_info":{
              "tid":90,"first_post_id":99,"forum_id":42,"forum_name":"徒步","avatar":"https://example.com/forum.jpg",
              "title":"沿溪散步","create_time":1700000000,"rich_abstract":[{"type":0,"text":"看这里"}],
              "author":{"id":19,"name_show":"青禾","portrait":"https://example.com/u.jpg"},
              "reply_num":52,"agree_num":527,"share_num":2,
              "media":[{"type":"pic","width":720,"height":284,"small_pic":"https://example.com/s.jpg",
                "big_pic":"https://example.com/b.jpg"}]
            }}]}}}
        """.trimIndent()).data!!
        val record = detail.relatedThreads.threads.single().thread!!
        val card = record.asFeedThread(agreed = true)
        assertEquals(90L, card.threadId)
        assertEquals("徒步", card.forumInfo?.name)
        assertEquals("https://example.com/forum.jpg", card.forumInfo?.avatar)
        assertEquals("青禾", card.author?.nameShow)
        assertEquals("https://example.com/u.jpg", card.author?.portrait)
        assertEquals("看这里", card.richAbstract.single().text)
        assertEquals(52, card.replyNum)
        assertEquals(528, card.agreeNum)
        assertEquals(1, card.agree?.hasAgree)
        assertEquals(99L, card.media.single().postId)
        assertEquals("https://example.com/s.jpg", card.media.single().bigPic)
        assertEquals("https://example.com/b.jpg", card.media.single().originPic)
        assertEquals(1, card.media.single().showOriginalBtn)
    }

    @Test fun newTopicFeedSeparatesHeatAndInteractionsAndKeepsNativePostMedia() {
        val json = Json { ignoreUnknownKeys = true; isLenient = true; coerceInputValues = true }
        val detail = json.decodeFromString<TopicDetailBean>("""
            {"no":0,"data":{"topic_info":{"discuss_num":"2485440","interaction_num_page":555247},
              "relate_thread":{"thread_list":[{"thread_info":{"tid":11278737775,"agree_num":536,
                "media":[{"type":"pic","small_pic":"https://example.com/s.jpg"}]}}]}}}
        """.trimIndent()).data!!
        assertEquals(555247L, detail.topicInfo?.interactions)
        assertEquals(2485440L, detail.topicInfo?.discussionCount)
        val thread = detail.relatedThreads.threads.single().thread!!
        assertEquals(11278737775L, thread.id)
        assertEquals("https://example.com/s.jpg", thread.media.single().thumbnail)
        assertEquals(536L, thread.likes)
    }
}
