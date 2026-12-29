@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package com.huanchengfly.tieba.post.ui.page.offline

import androidx.compose.foundation.clickable
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.Checkbox
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.res.vectorResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.github.panpf.sketch.compose.AsyncImage
import com.huanchengfly.tieba.post.R
import com.huanchengfly.tieba.post.ui.common.LocalContentBlockRules
import com.huanchengfly.tieba.post.ui.page.destinations.OfflineThreadPageDestination
import com.huanchengfly.tieba.post.ui.page.destinations.ThreadPageDestination
import com.huanchengfly.tieba.post.ui.widgets.compose.BackNavigationIcon
import com.huanchengfly.tieba.post.utils.AccountUtil.LocalAccount
import com.ramcosta.composedestinations.annotation.Destination
import com.ramcosta.composedestinations.navigation.DestinationsNavigator
import kotlinx.coroutines.launch

@Destination
@Composable
fun OfflineThreadsPage(navigator: DestinationsNavigator) {
    val context = LocalContext.current
    val owner = LocalAccount.current?.uid
    val scope = rememberCoroutineScope()
    var threads by remember(owner) { mutableStateOf<List<OfflineThread>?>(null) }
    var pending by remember(owner) { mutableStateOf<OfflineThread?>(null) }
    var usage by remember(owner) { mutableStateOf(0L) }
    var limit by remember(owner) { mutableStateOf(OfflineThreads.limit(context, owner)) }
    var result by remember(owner) { mutableStateOf("") }
    var verifying by remember(owner) { mutableStateOf(false) }
    var manage by remember(owner) { mutableStateOf(false) }
    var selecting by remember(owner) { mutableStateOf(false) }
    var selection by remember(owner) { mutableStateOf(emptySet<Long>()) }
    fun cancelSelection() {
        selecting = false
        selection = emptySet()
    }
    androidx.activity.compose.BackHandler(selecting) { cancelSelection() }
    var clearAll by remember(owner) { mutableStateOf(false) }
    suspend fun reload() {
        threads = OfflineThreads.list(context, owner)
        usage = OfflineThreads.usage(context, owner)
    }
    LaunchedEffect(owner) { reload() }
    if (manage) AlertDialog(
        onDismissRequest = { manage = false },
        title = { Text("离线存储上限") },
        text = {
            androidx.compose.foundation.layout.Column(Modifier.verticalScroll(rememberScrollState())) {
                Text("调低上限会暂停超额保存，已有内容会保留。")
                TextButton(enabled = !verifying, onClick = {
                    verifying = true
                    result = "正在检查…"
                    scope.launch {
                        try {
                            val issues = OfflineThreads.verify(context, owner)
                            result = if (issues == 0) "检查通过" else "发现 $issues 处异常，请重新保存相关帖子"
                        } finally { verifying = false }
                    }
                }) { Text("检查离线文件") }
                if (result.isNotEmpty()) Text(result, style = MaterialTheme.typography.bodySmall)
                OfflineThreads.limits.forEach { size ->
                    TextButton(onClick = {
                        OfflineThreads.setLimit(context, owner, size)
                        limit = size
                        manage = false
                    }) { Text(if (size == limit) "$size MB · 当前" else "$size MB") }
                }
            }
        },
        dismissButton = { TextButton(onClick = { manage = false; clearAll = true }) { Text("清空离线内容") } },
        confirmButton = { TextButton(onClick = { manage = false }) { Text("关闭") } },
    )
    if (clearAll) AlertDialog(
        onDismissRequest = { clearAll = false },
        title = { Text(if (selecting) "删除选中的 ${selection.size} 篇离线帖？" else "清空当前账号的离线内容？") },
        text = { Text("将移除已保存的帖子及图片，无法撤销。") },
        confirmButton = { TextButton(onClick = {
            clearAll = false
            val batch = selection.takeIf { selecting }
            cancelSelection()
            scope.launch {
                if (batch == null) OfflineThreads.clear(context, owner)
                else batch.forEach { id -> OfflineThreads.delete(context, owner, id) }
                reload()
            }
        }) { Text("删除") } },
        dismissButton = { TextButton(onClick = { clearAll = false }) { Text("取消") } },
    )
    pending?.let { thread ->
        AlertDialog(
            onDismissRequest = { pending = null },
            title = { Text(stringResource(R.string.offline_delete)) },
            text = { Text(thread.title) },
            confirmButton = { TextButton(onClick = {
                pending = null
                scope.launch {
                    OfflineThreads.delete(context, owner, thread.id)
                    reload()
                }
            }) { Text(stringResource(R.string.offline_delete)) } },
            dismissButton = { TextButton(onClick = { pending = null }) { Text(stringResource(R.string.button_cancel)) } },
        )
    }
    Scaffold(topBar = {
        TopAppBar(title = { Text(stringResource(R.string.offline_threads)) },
            navigationIcon = { BackNavigationIcon { if (selecting) cancelSelection() else navigator.navigateUp() } },
            actions = {
                if (selecting) {
                    TextButton(onClick = { clearAll = true }, enabled = selection.isNotEmpty()) {
                        Text("删除 (${selection.size})")
                    }
                } else if (!threads.isNullOrEmpty()) {
                    TextButton(onClick = { selecting = true }) { Text("多选") }
                }
            })
    }) { padding ->
        LazyColumn(Modifier.padding(padding).fillMaxSize()) {
            if (!selecting) item {
                ListItem(
                    headlineContent = { Text("离线存储 · " + android.text.format.Formatter.formatShortFileSize(context, usage) + " / $limit MB") },
                    supportingContent = {
                        androidx.compose.material3.LinearProgressIndicator(
                            progress = { (usage / (limit * 1048576f)).coerceIn(0f, 1f) },
                            modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
                        )
                    },
                    trailingContent = { TextButton(onClick = { manage = true }) { Text("管理") } },
                    modifier = Modifier.clickable { manage = true },
                )
            }
            if (threads?.isEmpty() == true) item {
                Text(stringResource(R.string.offline_empty), Modifier.padding(20.dp))
            }
            items(threads.orEmpty(), key = { it.id }) { thread ->
                fun toggle() {
                    selection = if (thread.id in selection) selection - thread.id else selection + thread.id
                }
                ListItem(
                    headlineContent = { Text(thread.title, maxLines = 2, overflow = TextOverflow.Ellipsis) },
                    supportingContent = { Text(stringResource(R.string.offline_thread_summary, thread.forum, thread.floors.size)) },
                    modifier = Modifier.clickable {
                        if (selecting) toggle() else navigator.navigate(OfflineThreadPageDestination(thread.id))
                    },
                    trailingContent = {
                        if (selecting) Checkbox(thread.id in selection, { toggle() })
                        else IconButton(onClick = { pending = thread }) {
                            Icon(ImageVector.vectorResource(R.drawable.ms_delete), stringResource(R.string.offline_delete))
                        }
                    },
                )
            }
        }
    }
}

@Destination
@Composable
fun OfflineThreadPage(navigator: DestinationsNavigator, threadId: Long) {
    val context = LocalContext.current
    val owner = LocalAccount.current?.uid
    val rules = LocalContentBlockRules.current
    var thread by remember(owner, threadId) { mutableStateOf<OfflineThread?>(null) }
    LaunchedEffect(owner, threadId) { thread = OfflineThreads.get(context, owner, threadId) }
    Scaffold(topBar = {
        TopAppBar(
            title = { Text(stringResource(R.string.offline_threads)) },
            navigationIcon = { BackNavigationIcon { navigator.navigateUp() } },
            actions = { TextButton(onClick = { navigator.navigate(ThreadPageDestination(threadId = threadId)) }) {
                Text(stringResource(R.string.offline_open_online))
            } },
        )
    }) { padding ->
        LazyColumn(Modifier.padding(padding).fillMaxSize()) {
            val snapshot = thread ?: return@LazyColumn
            if (rules.blocksForum(snapshot.forum)) {
                item { Text(stringResource(R.string.tip_blocked_thread), Modifier.padding(20.dp)) }
                return@LazyColumn
            }
            item {
                Text(snapshot.title, Modifier.padding(16.dp), style = MaterialTheme.typography.headlineSmall)
                Text(stringResource(R.string.offline_scope), Modifier.padding(horizontal = 16.dp))
            }
            val floors = snapshot.floors.filterNot {
                rules.blocksUser(it.author) || (it.number != 1 && rules.blocksComment(it.body.joinToString("") { part -> part.text }))
            }
            items(floors) { floor ->
                HorizontalDivider()
                Text(stringResource(R.string.thread_find_floor, floor.number) + "  " + floor.author,
                    Modifier.padding(horizontal = 16.dp, vertical = 8.dp), style = MaterialTheme.typography.titleSmall)
                floor.body.forEach { part ->
                    if (part.text.isNotBlank()) Text(part.text, Modifier.padding(horizontal = 16.dp, vertical = 4.dp))
                    part.image?.let { image ->
                        AsyncImage(
                            imageUri = OfflineThreads.image(context, owner, threadId, image).toString(),
                            contentDescription = stringResource(R.string.offline_saved_image),
                            contentScale = ContentScale.Fit,
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp).heightIn(max = 420.dp),
                        )
                    }
                }
                floor.replies.filterNot { rules.blocksUser(it.author) || rules.blocksComment(it.body) }.forEach {
                    Text(listOf(it.author, it.body).filter(String::isNotBlank).joinToString("\n"), Modifier.padding(start = 32.dp, end = 16.dp, top = 4.dp, bottom = 4.dp),
                        style = MaterialTheme.typography.bodySmall)
                    it.images.forEach { image ->
                        AsyncImage(
                            imageUri = OfflineThreads.image(context, owner, threadId, image).toString(),
                            contentDescription = stringResource(R.string.offline_saved_image),
                            contentScale = ContentScale.Fit,
                            modifier = Modifier.fillMaxWidth().padding(start = 32.dp, end = 16.dp).heightIn(max = 320.dp),
                        )
                    }
                }
            }
        }
    }
}
