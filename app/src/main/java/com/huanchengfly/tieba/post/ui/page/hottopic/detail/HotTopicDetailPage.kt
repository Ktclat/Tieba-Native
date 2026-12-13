@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package com.huanchengfly.tieba.post.ui.page.hottopic.detail

import android.net.Uri
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.size
import androidx.compose.ui.Alignment
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import com.huanchengfly.tieba.post.R
import com.huanchengfly.tieba.post.api.models.TopicDetailDataBean
import com.huanchengfly.tieba.post.api.retrofit.RetrofitTiebaApi
import com.huanchengfly.tieba.post.ui.common.LocalContentBlockRules
import com.huanchengfly.tieba.post.ui.page.destinations.ForumPageDestination
import com.huanchengfly.tieba.post.ui.page.destinations.ThreadPageDestination
import com.huanchengfly.tieba.post.ui.page.destinations.WebViewPageDestination
import com.huanchengfly.tieba.post.ui.widgets.compose.BackNavigationIcon
import com.huanchengfly.tieba.post.ui.widgets.compose.NetworkImage
import com.huanchengfly.tieba.post.utils.StringUtil.getShortNumString
import com.ramcosta.composedestinations.annotation.Destination
import com.ramcosta.composedestinations.navigation.DestinationsNavigator
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

internal data class HotTopicDetailState(
    val details: TopicDetailDataBean? = null,
    val loading: Boolean = false,
    val failed: Boolean = false,
    val pageSize: Int = 30,
)

internal class HotTopicDetailViewModel : ViewModel() {
    private val mutableState = MutableStateFlow(HotTopicDetailState())
    val state = mutableState.asStateFlow()

    fun start(id: Long, name: String) {
        if (state.value.details == null && !state.value.failed) load(id, name)
    }

    fun load(id: Long, name: String) {
        if (state.value.loading) return
        val previous = state.value
        // This endpoint rejects pn > 1. It serves an expanding prefix for larger rn.
        val size = if (previous.details == null) 30 else (previous.pageSize + 30).coerceAtMost(100)
        mutableState.value = previous.copy(loading = true, failed = false)
        viewModelScope.launch {
            try {
                val response = RetrofitTiebaApi.HYBRID_TIEBA_API.topicDetailFlow(
                    topicId = id.toString(), topicName = name, page = 1, pageSize = size,
                ).first()
                check(response.errorCode == 0)
                val incoming = checkNotNull(response.data)
                val existing = previous.details?.relatedThreads?.threads.orEmpty()
                val merged = (existing + incoming.relatedThreads.threads)
                    .filter { (it.thread?.id ?: 0) > 0 }.distinctBy { it.thread?.id }
                mutableState.value = HotTopicDetailState(
                    details = incoming.copy(
                        relatedThreads = incoming.relatedThreads.copy(threads = merged),
                        hasMore = incoming.hasMore && merged.size > existing.size && size < 100,
                    ),
                    pageSize = size,
                )
            } catch (error: CancellationException) {
                throw error
            } catch (_: Exception) {
                mutableState.value = previous.copy(failed = true)
            }
        }
    }
}

internal fun publicTopicUrl(topicId: Long, topicName: String): String =
    Uri.Builder().scheme("https").authority("tieba.baidu.com").path("/hottopic/browse/hottopic")
        .appendQueryParameter("topic_id", topicId.toString())
        .appendQueryParameter("topic_name", topicName)
        .build().toString()

@Destination
@Composable
fun HotTopicDetailPage(
    topicId: Long,
    topicName: String,
    topicDescription: String = "",
    topicImage: String = "",
    navigator: DestinationsNavigator,
) {
    val viewModel: HotTopicDetailViewModel = viewModel()
    val state by viewModel.state.collectAsStateWithLifecycle()
    LaunchedEffect(topicId, topicName) { viewModel.start(topicId, topicName) }
    HotTopicDetailContent(
        topicName = topicName,
        topicDescription = topicDescription,
        topicImage = topicImage,
        state = state,
        onBack = { navigator.navigateUp() },
        onLoad = { viewModel.load(topicId, topicName) },
        onOpenWeb = { navigator.navigate(WebViewPageDestination(publicTopicUrl(topicId, topicName))) },
        onOpenForum = { navigator.navigate(ForumPageDestination(it)) },
        onOpenThread = { navigator.navigate(ThreadPageDestination(it)) },
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun HotTopicDetailContent(
    topicName: String,
    topicDescription: String,
    topicImage: String,
    state: HotTopicDetailState,
    onBack: () -> Unit,
    onLoad: () -> Unit,
    onOpenWeb: () -> Unit,
    onOpenForum: (String) -> Unit,
    onOpenThread: (Long) -> Unit,
) {
    val info = state.details?.topicInfo
    val rules = LocalContentBlockRules.current
    val forums = state.details?.relatedForums.orEmpty()
        .filter { it.name.isNotBlank() && !rules.blocksForum(it.name) }.distinctBy { it.name }
    val pinned = state.details?.specialTopics.orEmpty().flatMap { it.threads }.filter { it.id > 0 }
    val related = state.details?.relatedThreads?.threads.orEmpty().mapNotNull { it.thread?.takeIf { post -> post.id > 0 } }
    val candidates = (pinned + related).distinctBy { it.id }
    val threads = candidates.filterNot { rules.blocksForum(it.forumName) || rules.blocksUser(it.author?.name, it.author?.displayName) }

    Scaffold(topBar = {
        TopAppBar(
            title = { Text(stringResource(R.string.hot_topic_details)) },
            navigationIcon = { BackNavigationIcon(onBackPressed = onBack) },
        )
    }) { insets ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(insets),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    val picture = info?.image.orEmpty().ifBlank { topicImage }
                    if (picture.isNotBlank()) {
                        NetworkImage(
                            picture, null,
                            modifier = Modifier.fillMaxWidth().aspectRatio(2.8f).clip(MaterialTheme.shapes.large),
                            contentScale = ContentScale.Crop,
                        )
                    }
                    Text(info?.name.orEmpty().ifBlank { topicName }, style = MaterialTheme.typography.titleLarge)
                    val description = info?.description.orEmpty().ifBlank { topicDescription }
                    if (description.isNotBlank()) Text(description, style = MaterialTheme.typography.bodyMedium)
                    if (info != null) {
                        Text(
                            listOfNotNull(
                                info.interactions?.let { stringResource(R.string.hot_topic_heat, info.discussionCount.getShortNumString()) },
                                stringResource(R.string.hot_topic_discussions, (info.interactions ?: info.discussionCount).getShortNumString()),
                            ).joinToString("  ·  "),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            style = MaterialTheme.typography.labelMedium,
                        )
                    }
                }
            }
            if (forums.isNotEmpty()) item {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(stringResource(R.string.hot_related_forums), style = MaterialTheme.typography.titleMedium)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        forums.forEach { forum ->
                            AssistChip(
                                onClick = { onOpenForum(forum.name) },
                                label = { Text(forum.name, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                            )
                        }
                    }
                }
            }
            if (state.details != null) item {
                Text(stringResource(R.string.hot_related_threads), style = MaterialTheme.typography.titleMedium)
                if (threads.isEmpty() && !state.loading && !state.failed) {
                    Text(
                        stringResource(if (candidates.isEmpty()) R.string.hot_topic_no_threads else R.string.local_rules_filtered_page),
                        style = MaterialTheme.typography.bodyMedium,
                    )
                }
            }
            items(threads, key = { it.id }) { thread ->
                Card(
                    onClick = { onOpenThread(thread.id) },
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                ) {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        val byline = listOf(thread.forumName, thread.author?.let { it.displayName.ifBlank { it.name } }.orEmpty())
                            .filter(String::isNotBlank).joinToString(" · ")
                        if (byline.isNotBlank()) Text(
                            byline, style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary, maxLines = 1, overflow = TextOverflow.Ellipsis,
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text(thread.title.ifBlank { thread.summary.ifBlank { stringResource(R.string.hot_related_thread) } },
                                    style = MaterialTheme.typography.titleMedium, maxLines = 3, overflow = TextOverflow.Ellipsis)
                                if (thread.title.isNotBlank() && thread.summary.isNotBlank() && thread.title != thread.summary) {
                                    Text(thread.summary, style = MaterialTheme.typography.bodyMedium, maxLines = 3, overflow = TextOverflow.Ellipsis)
                                }
                            }
                            val preview = thread.media.firstOrNull()?.let { it.thumbnail.ifBlank { it.picture } }
                            if (!preview.isNullOrBlank()) NetworkImage(
                                preview, null, modifier = Modifier.size(84.dp).clip(MaterialTheme.shapes.medium),
                                contentScale = ContentScale.Crop,
                            )
                        }
                        val replies = stringResource(R.string.hot_topic_thread_replies, thread.replyCount.getShortNumString())
                        Text(
                            stringResource(R.string.hot_topic_thread_likes, thread.likes.getShortNumString()) + " · " + replies,
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
            if (state.loading) item { LinearProgressIndicator(Modifier.fillMaxWidth()) }
            if (!state.loading && !state.failed && state.details?.hasMore == true) item {
                TextButton(onClick = onLoad, modifier = Modifier.fillMaxWidth()) { Text(stringResource(R.string.hot_topic_more)) }
            }
            if (state.failed || !state.loading && state.details != null && candidates.isEmpty()) item {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    if (state.failed) Text(stringResource(R.string.hot_topic_load_error))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (state.failed) Button(onClick = onLoad) { Text(stringResource(R.string.button_retry)) }
                        TextButton(onClick = onOpenWeb) { Text(stringResource(R.string.hot_topic_open_web)) }
                    }
                }
            }
        }
    }
}
