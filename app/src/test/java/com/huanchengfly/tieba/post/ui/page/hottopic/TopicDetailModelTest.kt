package com.huanchengfly.tieba.post.ui.page.hottopic

import com.huanchengfly.tieba.post.api.models.TopicDetailBean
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
}
