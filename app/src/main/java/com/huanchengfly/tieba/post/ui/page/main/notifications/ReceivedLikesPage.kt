package com.huanchengfly.tieba.post.ui.page.main.notifications

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.ListItem
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.huanchengfly.tieba.post.R
import com.huanchengfly.tieba.post.api.ClientVersion
import com.huanchengfly.tieba.post.api.buildCommonRequest
import com.huanchengfly.tieba.post.api.buildProtobufRequestBody
import com.huanchengfly.tieba.post.api.models.protos.agreeInbox.AgreeInboxQuery
import com.huanchengfly.tieba.post.api.models.protos.agreeInbox.AgreeInboxRequest
import com.huanchengfly.tieba.post.api.models.protos.agreeInbox.AgreeNotice
import com.huanchengfly.tieba.post.api.retrofit.RetrofitTiebaApi
import com.huanchengfly.tieba.post.ui.common.LocalContentBlockRules
import com.huanchengfly.tieba.post.ui.page.LocalNavigator
import com.huanchengfly.tieba.post.ui.page.destinations.ThreadPageDestination
import com.huanchengfly.tieba.post.ui.widgets.compose.Avatar
import com.huanchengfly.tieba.post.utils.AccountUtil
import com.huanchengfly.tieba.post.utils.StringUtil
import java.text.DateFormat
import java.util.Date
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun ReceivedLikesPage(accountId: String) = key(accountId) {
    val navigator = LocalNavigator.current
    val scope = rememberCoroutineScope()
    val filters = LocalContentBlockRules.current
    var messages by remember { mutableStateOf(emptyList<AgreeNotice>()) }
    var cursor by remember { mutableStateOf<Long?>(null) }
    var loading by remember { mutableStateOf(false) }
    var failure by remember { mutableStateOf<Long?>(null) }
    var initialDone by remember { mutableStateOf(false) }
    var refreshing by remember { mutableStateOf(false) }

    fun load(after: Long) {
        if (loading || accountId != AccountUtil.getLoginInfo()?.uid) return
        loading = true
        refreshing = after == 0L && initialDone
        failure = null
        scope.launch {
            try {
                val client = ClientVersion.TIEBA_V12
                val common = buildCommonRequest(clientVersion = client)
                check(accountId == AccountUtil.getLoginInfo()?.uid)
                val request = AgreeInboxRequest(AgreeInboxQuery(
                    common = common, id = after, rn = 20, scr_w = common.scr_w,
                    scr_h = common.scr_h, scr_dip = common.scr_dip.toInt(),
                ))
                val response = RetrofitTiebaApi.OFFICIAL_PROTOBUF_TIEBA_V12_API
                    .agreeInboxFlow(buildProtobufRequestBody(request, client, formBduss = requireNotNull(common.BDUSS))).first()
                check((response.error?.error_code ?: 0) == 0)
                val page = requireNotNull(response.data_)
                if (accountId != AccountUtil.getLoginInfo()?.uid) return@launch
                messages = ((if (after == 0L) emptyList() else messages) + page.agree_list).distinctBy { it.id }
                cursor = page.agree_list.lastOrNull()?.id?.takeIf { page.has_more != 0 && it != after && it != 0L }
                initialDone = true
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                failure = after
            } finally {
                loading = false
                refreshing = false
            }
        }
    }

    LaunchedEffect(Unit) { load(0L) }
    val visible = remember(messages, filters) {
        messages.filterNot {
            filters.blocksForum(it.thread_info?.forumName) || filters.blocksUser(it.agreeer?.name, it.agreeer?.nameShow) ||
                filters.blocksComment(it.post_info?.content?.joinToString("") { part -> part.text })
        }
    }
    PullToRefreshBox(isRefreshing = refreshing, onRefresh = { load(0L) }, modifier = Modifier.fillMaxSize()) {
        LazyColumn(Modifier.fillMaxSize()) {
            items(visible, key = { it.id }) { notice ->
                val author = notice.agreeer
                val thread = notice.thread_info
                val threadId = thread?.threadId?.takeIf { it > 0 } ?: thread?.id ?: 0L
                val postId = notice.post_info?.id ?: 0L
                val isReply = postId > 0 && postId != thread?.firstPostId && notice.post_info?.floor != 1
                val preview = if (notice.is_del != 0) stringResource(R.string.received_likes_deleted)
                    else notice.post_info?.content?.joinToString("") { it.text }.orEmpty().ifBlank { thread?.title.orEmpty() }
                val time = remember(notice.time) {
                    if (notice.time == 0) "" else DateFormat.getDateTimeInstance(DateFormat.SHORT, DateFormat.SHORT)
                        .format(Date(Integer.toUnsignedLong(notice.time) * 1000))
                }
                val who = author?.nameShow.orEmpty().ifBlank { author?.name.orEmpty() }
                    .ifBlank { stringResource(R.string.received_likes_user) }
                ListItem(
                    colors = ListItemDefaults.colors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)
                        .clip(MaterialTheme.shapes.large).clickable(enabled = threadId > 0 && notice.is_del == 0) {
                        navigator.navigate(ThreadPageDestination(
                            threadId = threadId, postId = postId, scrollToReply = isReply,
                            forumId = thread?.forumId?.takeIf { it > 0 },
                        ))
                    },
                    headlineContent = {
                        val action = stringResource(if (isReply) R.string.received_likes_reply else R.string.received_likes_thread)
                        Text("$who $action", maxLines = 1, overflow = TextOverflow.Ellipsis)
                    },
                    supportingContent = {
                        Column {
                            if (preview.isNotBlank()) Text(preview, maxLines = 2, overflow = TextOverflow.Ellipsis)
                            if (time.isNotBlank()) Text(time, Modifier.padding(top = 4.dp),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    },
                    leadingContent = { Avatar(StringUtil.getAvatarUrl(author?.portrait), 40.dp, null) },
                )
            }
            item {
                Box(Modifier.fillMaxWidth().padding(16.dp), contentAlignment = Alignment.Center) {
                    val failedCursor = failure
                    val next = cursor
                    when {
                        loading && !refreshing -> LinearProgressIndicator()
                        failedCursor != null -> TextButton(onClick = { load(failedCursor) }) {
                            Text(stringResource(R.string.received_likes_error) + " · " + stringResource(R.string.btn_refresh))
                        }
                        next != null -> TextButton(onClick = { load(next) }) { Text(stringResource(R.string.received_likes_more)) }
                        initialDone && visible.isEmpty() -> Text(stringResource(R.string.received_likes_empty))
                    }
                }
            }
        }
    }
}
