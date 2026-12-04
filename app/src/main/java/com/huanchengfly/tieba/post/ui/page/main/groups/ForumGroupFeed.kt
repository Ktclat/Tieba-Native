package com.huanchengfly.tieba.post.ui.page.main.groups

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.huanchengfly.tieba.post.R
import com.huanchengfly.tieba.post.api.ForumSortType
import com.huanchengfly.tieba.post.api.TiebaApi
import com.huanchengfly.tieba.post.api.models.protos.SimpleForum
import com.huanchengfly.tieba.post.api.models.protos.ThreadInfo
import com.huanchengfly.tieba.post.api.models.protos.hasAgree
import com.huanchengfly.tieba.post.api.models.protos.updateAgreeStatus
import com.huanchengfly.tieba.post.arch.GlobalEvent
import com.huanchengfly.tieba.post.arch.onGlobalEvent
import com.huanchengfly.tieba.post.arch.wrapImmutable
import com.huanchengfly.tieba.post.repository.FrsPageRepository
import com.huanchengfly.tieba.post.toastShort
import com.huanchengfly.tieba.post.ui.common.LocalContentBlockRules
import com.huanchengfly.tieba.post.ui.models.blocksThread
import com.huanchengfly.tieba.post.ui.page.LocalNavigator
import com.huanchengfly.tieba.post.ui.page.destinations.ForumPageDestination
import com.huanchengfly.tieba.post.ui.page.destinations.ThreadPageDestination
import com.huanchengfly.tieba.post.ui.page.destinations.UserProfilePageDestination
import com.huanchengfly.tieba.post.ui.page.main.LocalFloatingFeedClearance
import com.huanchengfly.tieba.post.ui.widgets.compose.Container
import com.huanchengfly.tieba.post.ui.widgets.compose.FeedCard
import com.huanchengfly.tieba.post.ui.widgets.compose.LocalShouldLoad
import com.huanchengfly.tieba.post.ui.widgets.compose.MyLazyColumn
import com.huanchengfly.tieba.post.ui.widgets.compose.PullToRefreshLayout
import com.huanchengfly.tieba.post.utils.AccountUtil
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit

private data class ForumPageResult(val threads: List<ThreadInfo>, val next: Int?)

internal fun orderedGroupThreads(threads: List<ThreadInfo>): List<ThreadInfo> = threads
    .distinctBy { it.threadId }
    .sortedWith(compareByDescending<ThreadInfo> { it.createTime }.thenByDescending { it.threadId })

@Composable
internal fun ForumGroupFeed(accountId: String, group: ForumGroup) {
    val context = LocalContext.current
    val rules = LocalContentBlockRules.current
    val navigator = LocalNavigator.current
    val active = LocalShouldLoad.current
    val scope = rememberCoroutineScope()
    val forums = remember(group.forums, rules) { group.forums.filterNot { rules.blocksForum(it.name) } }
    var threads by remember(forums) { mutableStateOf<List<ThreadInfo>>(emptyList()) }
    var nextPages by remember(forums) { mutableStateOf<Map<GroupForum, Int>>(emptyMap()) }
    var failures by remember(forums) { mutableStateOf<Map<GroupForum, Int>>(emptyMap()) }
    var loading by remember(forums) { mutableStateOf(false) }
    var initialized by remember(forums) { mutableStateOf(false) }
    var pendingLikes by remember(forums) { mutableStateOf<Set<Long>>(emptySet()) }

    suspend fun load(pages: Map<GroupForum, Int>, refresh: Boolean = false) {
        if (loading || pages.isEmpty() || AccountUtil.getLoginInfo()?.uid != accountId) return
        loading = true
        try {
            val results = coroutineScope {
                val limit = Semaphore(4)
                pages.map { (forum, page) ->
                    async {
                        forum to limit.withPermit {
                            try {
                                fetchGroupForum(accountId, forum, page)
                            } catch (cancelled: CancellationException) {
                                throw cancelled
                            } catch (_: Exception) {
                                null
                            }
                        }
                    }
                }.awaitAll().toMap()
            }
            if (AccountUtil.getLoginInfo()?.uid != accountId) return
            val replaced = results.filter { (forum, result) -> result != null && pages[forum] == 1 }.keys.map { it.id }.toSet()
            val current = threads.filterNot { it.forumId in replaced }
            threads = orderedGroupThreads(current + results.values.filterNotNull().flatMap { it.threads })
            failures = (if (refresh) emptyMap() else failures - pages.keys) +
                pages.filterKeys { results[it] == null }
            nextPages = (if (refresh) emptyMap() else nextPages - pages.keys) +
                results.mapNotNull { (forum, result) -> result?.next?.let { forum to it } }
            initialized = true
        } finally {
            loading = false
        }
    }

    LaunchedEffect(active, forums) {
        if (active && !initialized) load(forums.associateWith { 1 })
    }
    if (active) {
        onGlobalEvent<GlobalEvent.Refresh>(filter = { it.key == "concern" }) {
            load(forums.associateWith { 1 }, refresh = true)
        }
    }

    val visible = remember(threads, rules) { threads.filterNot { rules.blocksThread(it) } }
    PullToRefreshLayout(
        refreshing = loading && visible.isNotEmpty(),
        onRefresh = { scope.launch { load(forums.associateWith { 1 }, refresh = true) } },
    ) {
        MyLazyColumn(
            modifier = Modifier.fillMaxWidth(),
            contentPadding = PaddingValues(bottom = LocalFloatingFeedClearance.current + 12.dp),
        ) {
            items(visible, key = { it.threadId }) { thread ->
                Container {
                    FeedCard(
                        item = wrapImmutable(thread),
                        onClick = { navigator.navigate(ThreadPageDestination(it.threadId, it.forumId, threadInfo = it)) },
                        onClickReply = { navigator.navigate(ThreadPageDestination(it.threadId, it.forumId, scrollToReply = true)) },
                        onClickForum = { navigator.navigate(ForumPageDestination(it.name)) },
                        onClickUser = { if (it.id > 0L) navigator.navigate(UserProfilePageDestination(it.id)) },
                        onAgree = { item ->
                            if (item.firstPostId > 0 && item.threadId !in pendingLikes && AccountUtil.getLoginInfo()?.uid == accountId) {
                                pendingLikes += item.threadId
                                scope.launch {
                                    try {
                                        val result = TiebaApi.getInstance()
                                            .opAgreeFlow(item.threadId.toString(), item.firstPostId.toString(), item.hasAgree, objType = 3)
                                            .first()
                                        check(result.errorCode == null || result.errorCode == "0")
                                        threads = threads.map {
                                            if (it.threadId == item.threadId) it.updateAgreeStatus(item.hasAgree xor 1) else it
                                        }
                                    } catch (cancelled: CancellationException) {
                                        throw cancelled
                                    } catch (_: Exception) {
                                        context.toastShort(R.string.forum_group_action_failed)
                                    } finally {
                                        pendingLikes -= item.threadId
                                    }
                                }
                            }
                        },
                    )
                }
            }
            item {
                Box(Modifier.fillMaxWidth().padding(16.dp), contentAlignment = Alignment.Center) {
                    when {
                        forums.isEmpty() -> Text(stringResource(R.string.forum_group_no_forums))
                        loading -> CircularProgressIndicator()
                        failures.isNotEmpty() -> TextButton(onClick = { scope.launch { load(failures) } }) {
                            Text(stringResource(R.string.forum_group_load_error, failures.size) +
                                " · " + stringResource(R.string.button_retry))
                        }
                        nextPages.isNotEmpty() -> TextButton(onClick = { scope.launch { load(nextPages) } }) {
                            Text(stringResource(R.string.forum_group_load_more))
                        }
                        initialized && visible.isEmpty() -> Text(stringResource(R.string.forum_group_no_posts))
                    }
                }
            }
        }
    }
}

private suspend fun fetchGroupForum(accountId: String, forum: GroupForum, page: Int): ForumPageResult {
    check(AccountUtil.getLoginInfo()?.uid == accountId)
    val response = FrsPageRepository.frsPage(
        forum.name, page, if (page == 1) 1 else 2,
        ForumSortType.SEND_TIME.value, forceNew = true,
    ).first()
    check((response.error?.error_code ?: 0) == 0)
    val data = requireNotNull(response.data_)
    val threads = data.thread_list.mapNotNull { thread ->
        val tid = thread.threadId.takeIf { it > 0 } ?: thread.id.takeIf { it > 0 } ?: return@mapNotNull null
        thread.copy(
            threadId = tid,
            forumId = forum.id,
            forumName = forum.name,
            forumInfo = thread.forumInfo ?: SimpleForum(forum.id, forum.name, data.forum?.avatar.orEmpty()),
            lastTimeInt = thread.createTime.takeIf { it > 0 } ?: thread.lastTimeInt,
        )
    }
    return ForumPageResult(threads, (page + 1).takeIf { data.page?.has_more == 1 })
}
