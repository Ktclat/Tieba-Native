package com.huanchengfly.tieba.post.ui.page.main.notifications

import android.content.ActivityNotFoundException
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.ListItem
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.draw.clip
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.huanchengfly.tieba.post.R
import com.huanchengfly.tieba.post.api.TiebaApi
import com.huanchengfly.tieba.post.toastShort
import com.huanchengfly.tieba.post.ui.common.LocalContentBlockRules
import com.huanchengfly.tieba.post.ui.widgets.compose.LocalShouldLoad
import com.huanchengfly.tieba.post.utils.AccountUtil
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.isActive
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withTimeoutOrNull

private data class Channel(val forum: String, val name: String, val intent: Intent)

private fun channelIntent(link: String): Intent? {
    val uri = Uri.parse(link)
    return when {
        uri.scheme == "http" || uri.scheme == "https" -> {
            val host = uri.host ?: return null
            if (host != "tieba.baidu.com" && !host.endsWith(".tieba.baidu.com")) return null
            Intent(Intent.ACTION_VIEW, uri.buildUpon().scheme("https").build()).setPackage("com.baidu.tieba")
        }
        uri.scheme in setOf("com.baidu.tieba", "tbopen", "tieba", "tiebaclient") ->
            Intent(Intent.ACTION_VIEW, uri).setPackage("com.baidu.tieba")
        else -> null
    }
}

@Composable
internal fun ForumChannelsPage(accountId: String) {
    val context = LocalContext.current
    val active = LocalShouldLoad.current
    var forums by remember(accountId) { mutableStateOf<List<String>?>(null) }
    var remaining by remember(accountId) { mutableStateOf(emptyList<String>()) }
    var retry by remember(accountId) { mutableStateOf(emptyList<String>()) }
    var channels by remember(accountId) { mutableStateOf(emptyList<Channel>()) }
    var request by remember(accountId) { mutableStateOf(0) }
    var finished by remember(accountId) { mutableStateOf(-1) }
    val loading = finished != request
    val rules = LocalContentBlockRules.current
    val visibleChannels = channels.filterNot { rules.blocksForum(it.forum) }

    LaunchedEffect(accountId, active, request) {
        if (!active || !loading) return@LaunchedEffect
        val api = TiebaApi.getInstance()
        try {
            if (AccountUtil.getLoginInfo()?.uid != accountId) return@LaunchedEffect
            val followed = forums ?: withTimeoutOrNull(10_000) {
                api.forumRecommendNewFlow().first().data_?.like_forum?.map { it.forum_name }?.distinct()
            } ?: return@LaunchedEffect
            val queue = if (forums == null) followed else remaining + retry
            forums = followed
            val batch = queue.filterNot { rules.blocksForum(it) }.take(8)
            val outcomes = coroutineScope {
                batch.chunked(4).flatMap { group ->
                    group.map { forum ->
                        async {
                            val result = try {
                                withTimeoutOrNull(8_000) {
                                    val response = api.frsPage(forum, page = 1, loadType = 1, sortType = 0).first()
                                    if (response.error?.error_code?.let { it != 0 } == true) null
                                    else {
                                        val info = response.data_?.forum_group
                                        val named = info?.feed_card?.group_list.orEmpty().mapNotNull { item ->
                                            channelIntent(item.jump_url)?.let { Channel(forum, item.name.ifBlank { forum }, it) }
                                        }
                                        named.ifEmpty {
                                            info?.topbar_entrance?.jump_url?.let(::channelIntent)
                                                ?.let { listOf(Channel(forum, forum, it)) }.orEmpty()
                                        }
                                    }
                                }
                            } catch (cancelled: CancellationException) {
                                throw cancelled
                            } catch (_: Exception) {
                                null
                            }
                            forum to result
                        }
                    }.awaitAll()
                }
            }
            if (AccountUtil.getLoginInfo()?.uid != accountId) return@LaunchedEffect
            channels = (channels + outcomes.flatMap { it.second.orEmpty() })
                .distinctBy { it.forum to it.intent.dataString }
            remaining = queue.filterNot { it in batch || rules.blocksForum(it) }
            retry = outcomes.filter { it.second == null }.map { it.first }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            // Keep the page retryable when the followed-forums request fails.
        } finally {
            if (isActive) finished = request
        }
    }

    if (!loading && visibleChannels.isEmpty() && remaining.isEmpty() && retry.isEmpty()) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(stringResource(if (forums == null) R.string.channel_load_failed else R.string.channel_none))
                if (forums == null) TextButton(onClick = { request++ }) { Text(stringResource(R.string.button_retry)) }
            }
        }
    } else {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            if (visibleChannels.isNotEmpty()) item {
                Text("关注的吧 · 在百度贴吧中打开", style = androidx.compose.material3.MaterialTheme.typography.labelMedium,
                    color = androidx.compose.material3.MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(bottom = 10.dp))
            }
            items(visibleChannels, key = { "${it.forum}:${it.intent.dataString}" }) { channel ->
                ListItem(
                    leadingContent = {
                        androidx.compose.material3.Icon(androidx.compose.ui.res.painterResource(R.drawable.ms_chat), null,
                            tint = androidx.compose.material3.MaterialTheme.colorScheme.primary)
                    },
                    trailingContent = {
                        androidx.compose.material3.Icon(androidx.compose.ui.res.painterResource(R.drawable.ms_open_in_browser), null)
                    },
                    colors = androidx.compose.material3.ListItemDefaults.colors(
                        containerColor = androidx.compose.material3.MaterialTheme.colorScheme.surfaceContainerLow),
                    headlineContent = { Text(channel.name, maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis) },
                    supportingContent = { Text(stringResource(R.string.channel_forum_name, channel.forum)) },
                    modifier = Modifier.clip(androidx.compose.material3.MaterialTheme.shapes.large).clickable {
                        try {
                            context.startActivity(channel.intent)
                        } catch (_: ActivityNotFoundException) {
                            context.toastShort(R.string.channel_open_failed)
                        }
                    },
                )
            }
            item {
                if (loading) {
                    LinearProgressIndicator(Modifier.fillMaxWidth().padding(16.dp))
                } else if (remaining.isNotEmpty() || retry.isNotEmpty()) {
                    Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                        TextButton(onClick = { request++ }) {
                            Text(stringResource(if (remaining.isEmpty()) R.string.button_retry else R.string.channel_load_more))
                        }
                    }
                }
            }
        }
    }
}
