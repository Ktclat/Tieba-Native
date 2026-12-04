package com.huanchengfly.tieba.post.ui.page.settings.backup

import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test

class LocalBackupTest {
    @Test fun restoreAcceptsScopedDraftPathsAndHistory() {
        val backup = LocalBackup.decode("""
            {
              "version":1,
              "drafts":[{"path":"reply:24_91_null","text":"测试"}],
              "visits":[{"title":"主题","data":"24","type":2,"timestamp":200,"count":1}],
              "filters":{"local_block_regex_forum":"^Example$"}
            }
        """.trimIndent())
        assertEquals("reply:24_91_null", backup.drafts.single().path)
        assertEquals("24", backup.visits.single().data)
    }

    @Test fun rejectsInvalidRulesAndMismatchedDestinationsBeforeRestore() {
        assertThrows(IllegalArgumentException::class.java) {
            LocalBackup.decode("""{"version":1,"filters":{"local_block_regex_comment":"["}}""")
        }
        assertThrows(IllegalArgumentException::class.java) {
            LocalBackup.decode("""
                {
                  "version":1,
                  "drafts":[{"path":"reply:24_91_null","text":"测试","editor":{
                    "forumId":2,"forumName":"测试吧","threadId":25,"postId":91
                  }}]
                }
            """.trimIndent())
        }
    }
}
