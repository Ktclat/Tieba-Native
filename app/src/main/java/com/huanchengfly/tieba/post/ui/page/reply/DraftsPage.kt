@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package com.huanchengfly.tieba.post.ui.page.reply

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.res.vectorResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.huanchengfly.tieba.post.R
import com.huanchengfly.tieba.post.api.TiebaApi
import com.huanchengfly.tieba.post.toastShort
import com.huanchengfly.tieba.post.ui.page.destinations.ReplyPageDestination
import com.huanchengfly.tieba.post.ui.widgets.compose.BackNavigationIcon
import com.huanchengfly.tieba.post.utils.AccountUtil
import com.huanchengfly.tieba.post.utils.AccountUtil.LocalAccount
import com.ramcosta.composedestinations.annotation.Destination
import com.ramcosta.composedestinations.navigation.DestinationsNavigator
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

@Destination
@Composable
fun DraftsPage(navigator: DestinationsNavigator) {
    val context = LocalContext.current
    val accountId = LocalAccount.current?.uid
    val scope = rememberCoroutineScope()
    var drafts by remember(accountId) { mutableStateOf<List<ReplyDrafts.Item>?>(null) }
    var delete by remember(accountId) { mutableStateOf<ReplyDrafts.Item?>(null) }
    var opening by remember(accountId) { mutableStateOf(false) }
    LifecycleResumeEffect(accountId) {
        val job = scope.launch { drafts = accountId?.let { ReplyDrafts.list(it) }.orEmpty() }
        onPauseOrDispose { job.cancel() }
    }
    if (accountId != null) delete?.let { item ->
        AlertDialog(
            onDismissRequest = { delete = null },
            title = { Text(stringResource(R.string.draft_delete)) },
            confirmButton = { TextButton(onClick = {
                delete = null
                scope.launch {
                    ReplyDrafts.delete(accountId, item)
                    drafts = ReplyDrafts.list(accountId)
                }
            }) { Text(stringResource(R.string.draft_delete)) } },
            dismissButton = { TextButton(onClick = { delete = null }) { Text(stringResource(R.string.button_cancel)) } },
        )
    }
    Scaffold(topBar = {
        TopAppBar(title = { Text(stringResource(R.string.draft_box)) },
            navigationIcon = { BackNavigationIcon { navigator.navigateUp() } })
    }) { padding ->
        LazyColumn(Modifier.fillMaxSize().padding(padding)) {
            if (drafts?.isEmpty() == true) item {
                Text(stringResource(R.string.draft_empty), Modifier.padding(20.dp))
            }
            items(drafts.orEmpty(), key = { it.path }) { item ->
                val editor = item.editor
                ListItem(
                    modifier = Modifier.clickable(enabled = !opening) {
                        opening = true
                        scope.launch {
                            try {
                                val destination = resolveDraftEditor(editor)
                                if (AccountUtil.getLoginInfo()?.uid != accountId) return@launch
                                navigator.navigate(ReplyPageDestination(
                                    forumId = destination.forumId, forumName = destination.forumName,
                                    threadId = destination.threadId, postId = destination.postId,
                                    subPostId = destination.subPostId, replyUserId = destination.replyUserId,
                                    replyUserName = destination.replyUserName, replyUserPortrait = destination.replyUserPortrait,
                                    newThread = destination.threadId == 0L,
                                ))
                            } catch (cancelled: CancellationException) {
                                throw cancelled
                            } catch (_: Exception) {
                                context.toastShort(R.string.draft_open_failed)
                            } finally {
                                opening = false
                            }
                        }
                    },
                    headlineContent = {
                        Text(item.title.ifBlank { editor.forumName.ifBlank {
                            context.getString(if (editor.threadId == 0L) R.string.send_post else R.string.title_reply)
                        } }, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    },
                    supportingContent = { Text(item.body, maxLines = 2, overflow = TextOverflow.Ellipsis) },
                    trailingContent = {
                        IconButton(onClick = { delete = item }) {
                            Icon(ImageVector.vectorResource(R.drawable.ms_delete), stringResource(R.string.draft_delete))
                        }
                    },
                )
            }
        }
    }
}

private suspend fun resolveDraftEditor(editor: ReplyDrafts.Editor): ReplyDrafts.Editor {
    if (editor.forumId > 0 && editor.forumName.isNotBlank()) return editor
    val api = TiebaApi.getInstance()
    if (editor.threadId == 0L) {
        val forum = api.getForumDetailFlow(editor.forumId).first().data_?.forum_info
        return editor.copy(forumName = requireNotNull(forum?.forum_name?.takeIf { it.isNotBlank() }))
    }
    val forum = requireNotNull(api.pbPageFlow(editor.threadId).first().data_?.forum)
    return editor.copy(forumId = forum.id, forumName = forum.name)
}
