package com.huanchengfly.tieba.post.ui.page.thread

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.huanchengfly.tieba.post.R

internal data class ThreadFindEntry(
    val postId: Long,
    val floor: Int,
    val body: String,
    val nestedId: Long? = null,
    val latest: Boolean = false,
)

internal fun findThreadEntries(entries: List<ThreadFindEntry>, query: String): List<ThreadFindEntry> {
    val term = query.trim()
    if (term.isEmpty()) return emptyList()
    val floor = term.removePrefix("第").removePrefix("#").removeSuffix("楼").trim().toIntOrNull()
    return entries.filter {
        (floor == it.floor && it.nestedId == null) || it.body.contains(term, ignoreCase = true)
    }
}

internal fun nextReadingEntry(entries: List<ThreadFindEntry>, postId: Long, floor: Long?): ThreadFindEntry? {
    val anchor = entries.firstOrNull { it.postId == postId && it.nestedId == null }
    val lastFloor = anchor?.floor?.toLong() ?: floor ?: return anchor
    return entries.firstOrNull { it.nestedId == null && it.floor.toLong() == lastFloor + 1 } ?: anchor
}

@Composable
internal fun ThreadFindDialog(
    entries: List<ThreadFindEntry>,
    resumeFloor: Int? = null,
    onResume: () -> Unit = {},
    onDismiss: () -> Unit,
    onOpen: (ThreadFindEntry) -> Unit,
) {
    var query by remember { mutableStateOf("") }
    val term = query.trim()
    val matches = remember(term, entries) {
        if (term.isEmpty()) entries.filter { it.nestedId == null }.distinctBy { it.floor }.sortedBy { it.floor }
        else findThreadEntries(entries, term)
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.thread_find)) },
        text = {
            Column {
                OutlinedTextField(
                    value = query, onValueChange = { query = it },
                    label = { Text(stringResource(R.string.thread_find_hint)) },
                    supportingText = { Text(stringResource(R.string.thread_find_scope)) },
                    singleLine = true, modifier = Modifier.fillMaxWidth(),
                )
                if (term.isEmpty() && resumeFloor != null) {
                    TextButton(onClick = onResume) { Text("上次读到 ${resumeFloor} 楼 · 继续阅读") }
                }
                if (term.isNotEmpty() && matches.isEmpty()) {
                    Text(stringResource(R.string.thread_find_no_match), style = MaterialTheme.typography.bodyMedium)
                }
                LazyColumn(Modifier.fillMaxWidth().heightIn(max = 320.dp)) {
                    items(matches) { hit ->
                        val match = hit.body.indexOf(term, ignoreCase = true)
                        val start = (match - 28).coerceAtLeast(0)
                        val snippet = hit.body.substring(start, (start + 160).coerceAtMost(hit.body.length))
                        ListItem(
                            modifier = Modifier.clickable { onOpen(hit) },
                            headlineContent = {
                                Text(stringResource(
                                    if (hit.nestedId != null) R.string.thread_find_nested else R.string.thread_find_floor,
                                    hit.floor,
                                ))
                            },
                            supportingContent = {
                                Text((if (start > 0) "…" else "") + snippet, maxLines = 2, overflow = TextOverflow.Ellipsis)
                            },
                        )
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.btn_close)) } },
    )
}
