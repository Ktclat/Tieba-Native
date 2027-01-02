package com.huanchengfly.tieba.post.ui.page.settings

import android.content.ClipData
import android.content.ClipboardManager
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.huanchengfly.tieba.post.api.models.protos.CloudForum
import com.huanchengfly.tieba.post.repository.CloudChange
import com.huanchengfly.tieba.post.repository.cloudForums
import com.huanchengfly.tieba.post.repository.submit
import com.huanchengfly.tieba.post.ui.widgets.compose.BackNavigationIcon
import com.huanchengfly.tieba.post.ui.widgets.compose.MyScaffold
import com.huanchengfly.tieba.post.ui.widgets.compose.TitleCentredToolbar
import com.huanchengfly.tieba.post.utils.AccountUtil.LocalAccount
import com.huanchengfly.tieba.post.utils.LocalCrashes
import com.ramcosta.composedestinations.annotation.Destination
import com.ramcosta.composedestinations.navigation.DestinationsNavigator
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
internal fun ConfirmCloudChange(change: CloudChange, close: () -> Unit, updated: () -> Unit = {}) {
    val owner = LocalAccount.current?.uid ?: return
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var sending by remember { mutableStateOf(false) }
    var failure by remember(change, owner) { mutableStateOf<String?>(null) }
    AlertDialog(
        onDismissRequest = { if (!sending) close() },
        title = { Text(change.label) },
        text = { Text(when {
            failure != null -> failure.orEmpty()
            change is CloudChange.Privacy -> "此操作将同步到当前账号。隐藏后仍可能通过原帖链接访问。"
            else -> "此操作将同步到当前账号的首页推荐。本地屏蔽规则保持不变。"
        }) },
        confirmButton = {
            TextButton(enabled = !sending, onClick = {
                sending = true
                scope.launch {
                    try {
                        change.submit(owner)
                        Toast.makeText(context, "已更新", Toast.LENGTH_SHORT).show()
                        close()
                        updated()
                    } catch (e: CancellationException) { throw e }
                    catch (e: Exception) {
                        failure = when (e) {
                            is com.huanchengfly.tieba.post.api.retrofit.exception.TiebaException ->
                                "贴吧未接受本次操作（错误码 ${e.code}），请检查登录状态。"
                            is retrofit2.HttpException -> "请求失败（HTTP ${e.code()}），请稍后重试。"
                            is java.io.IOException -> "网络连接失败，请重试。"
                            else -> "未能确认操作结果，请重新打开列表核对。"
                        }
                    }
                    finally { sending = false }
                }
            }) { Text(if (sending) "提交中" else "确认") }
        },
        dismissButton = { TextButton(enabled = !sending, onClick = close) { Text("取消") } },
    )
}

@Destination
@Composable
fun CloudForumSettingsPage(navigator: DestinationsNavigator) {
    val owner = LocalAccount.current?.uid
    MyScaffold(topBar = {
        TitleCentredToolbar(title = "云端屏蔽的吧", navigationIcon = { BackNavigationIcon { navigator.navigateUp() } })
    }) { padding ->
        key(owner) {
            var rows by remember { mutableStateOf(emptyList<CloudForum>()) }
            var page by remember { mutableIntStateOf(1) }
            var reload by remember { mutableIntStateOf(0) }
            var more by remember { mutableStateOf(false) }
            var loading by remember { mutableStateOf(true) }
            var failed by remember { mutableStateOf(false) }
            var selected by remember { mutableStateOf<CloudChange?>(null) }
            selected?.let { ConfirmCloudChange(it, { selected = null }) { page = 1; reload++ } }
            LaunchedEffect(owner, page, reload) {
                if (owner == null) return@LaunchedEffect
                loading = true
                failed = false
                try {
                    val result = cloudForums(owner, page)
                    val before = if (page == 1) emptyList() else rows
                    rows = (before + result.forum_list).filter { it.forum_id > 0 }.distinctBy { it.forum_id }
                    more = result.has_more != 0 && rows.size > before.size
                } catch (e: CancellationException) { throw e }
                catch (_: Exception) { failed = true }
                finally { loading = false }
            }
            LazyColumn(Modifier.fillMaxSize().padding(padding), contentPadding = PaddingValues(16.dp)) {
                item {
                    Text(if (owner == null) "请先登录贴吧账号" else "在吧页右上角菜单中选择「屏蔽此吧推荐」。这里只管理账号的首页推荐。", style = MaterialTheme.typography.bodyMedium)
                }
                items(rows, key = { it.forum_id }) { forum ->
                    ListItem(headlineContent = { Text(forum.forum_name) }, trailingContent = {
                        TextButton(enabled = !loading, onClick = { selected = CloudChange.Forum(forum.forum_id, forum.forum_name, false) }) { Text("解除屏蔽") }
                    })
                }
                if (owner != null) item {
                    when {
                        loading -> LinearProgressIndicator(Modifier.fillMaxWidth().padding(vertical = 16.dp))
                        failed -> TextButton(onClick = { reload++ }) { Text("加载失败，点此重试") }
                        more -> TextButton(onClick = { page++ }) { Text("加载更多") }
                        rows.isEmpty() -> Text("暂无云端屏蔽", Modifier.padding(vertical = 24.dp))
                    }
                }
            }
        }
    }
}

@Destination
@Composable
fun CrashReportsPage(navigator: DestinationsNavigator) {
    val context = LocalContext.current
    val dir = remember { LocalCrashes.directory(context) }
    val scope = rememberCoroutineScope()
    var reports by remember { mutableStateOf(emptyMap<Long, String>()) }
    var selected by remember { mutableStateOf<Long?>(null) }
    var clear by remember { mutableStateOf(false) }
    var version by remember { mutableIntStateOf(0) }
    LaunchedEffect(version) {
        reports = withContext(Dispatchers.IO) {
            dir.listFiles().orEmpty().sortedByDescending { it.name }.mapNotNull { file ->
                val time = file.nameWithoutExtension.toLongOrNull() ?: return@mapNotNull null
                runCatching { time to file.readText() }.getOrNull()
            }.toMap()
        }
    }
    val export = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/plain")) { uri ->
        val text = reports[selected]
        if (uri != null && text != null) scope.launch {
            val ok = withContext(Dispatchers.IO) {
                runCatching { checkNotNull(context.contentResolver.openOutputStream(uri, "wt")).bufferedWriter().use { it.write(text) } }.isSuccess
            }
            Toast.makeText(context, if (ok) "已导出" else "导出失败", Toast.LENGTH_SHORT).show()
        }
    }
    if (clear) AlertDialog(onDismissRequest = { clear = false }, title = { Text("清空本地崩溃日志？") },
        confirmButton = { TextButton(onClick = {
            clear = false
            scope.launch {
                withContext(Dispatchers.IO) { dir.deleteRecursively() }
                selected = null
                version++
            }
        }) { Text("清空") } },
        dismissButton = { TextButton(onClick = { clear = false }) { Text("取消") } })
    MyScaffold(topBar = {
        TitleCentredToolbar(title = "崩溃日志", navigationIcon = { BackNavigationIcon { navigator.navigateUp() } })
    }) { padding ->
        LazyColumn(Modifier.fillMaxSize().padding(padding), contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            item { Text("仅在本机保留最近 5 次异常的调用栈，不记录异常消息，不自动上传。", style = MaterialTheme.typography.bodyMedium) }
            if (reports.isEmpty()) item { Text("暂无崩溃记录") }
            items(reports.keys.toList(), key = { it }) { time ->
                val text = reports.getValue(time)
                Card(onClick = { selected = if (selected == time) null else time }, modifier = Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(16.dp)) {
                        Text(java.text.DateFormat.getDateTimeInstance().format(java.util.Date(time)))
                        Text(text.lineSequence().drop(1).firstOrNull { !it.startsWith("Java 堆内存") }.orEmpty(), style = MaterialTheme.typography.labelLarge)
                        if (selected == time) {
                            Row {
                                TextButton(onClick = {
                                    context.getSystemService(ClipboardManager::class.java).setPrimaryClip(ClipData.newPlainText("崩溃日志", text))
                                }) { Text("复制") }
                                TextButton(onClick = { export.launch("tieba-$time.txt") }) { Text("导出") }
                            }
                            SelectionContainer { Text(text, style = MaterialTheme.typography.bodySmall) }
                        }
                    }
                }
            }
            if (reports.isNotEmpty()) item { TextButton(onClick = { clear = true }) { Text("清空记录") } }
        }
    }
}
