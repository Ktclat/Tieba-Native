package com.huanchengfly.tieba.post.ui.page.settings.backup

import androidx.datastore.preferences.core.mutablePreferencesOf
import com.huanchengfly.tieba.post.ui.page.main.groups.ForumGroups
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

    @Test fun accountScopedGroupsMergeOnceWithoutOverwritingLocalGroups() {
        val backup = LocalBackup.decode("""
            {
              "version":2,
              "createdAt":100,
              "forumGroups":[{"id":"imported","name":"数码","forums":[{"id":19,"name":"安卓"}]}]
            }
        """.trimIndent())
        val other = backup.forumGroups.single().copy(forums = emptyList())
        val preferences = mutablePreferencesOf()
        ForumGroups.mergeBackup(preferences, "current", listOf(other))
        ForumGroups.mergeBackup(preferences, "current", backup.forumGroups)
        ForumGroups.mergeBackup(preferences, "new", backup.forumGroups)
        ForumGroups.mergeBackup(preferences, "new", backup.forumGroups)

        assertEquals(setOf(BackupSection.Groups), backup.sections())
        assertEquals(emptyList<String>(), ForumGroups.snapshot(preferences, "current").single().forums)
        assertEquals(19L, ForumGroups.snapshot(preferences, "new").single().forums.single().id)
        assertEquals(emptyList<String>(), ForumGroups.snapshot(preferences, "other"))
    }
}
