@file:OptIn(androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class)

package com.huanchengfly.tieba.post.ui.page.main.groups

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.ListItem
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.huanchengfly.tieba.post.R

@Composable
internal fun ForumGroupSelector(
    groups: List<ForumGroup>,
    selectedId: String?,
    onSelect: (String?) -> Unit,
    modifier: Modifier = Modifier,
) {
    if (groups.isEmpty()) return
    LazyRow(
        modifier = modifier.fillMaxWidth(),
        contentPadding = PaddingValues(horizontal = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        item {
            FilterChip(
                selected = selectedId == null, onClick = { onSelect(null) },
                label = { Text(stringResource(R.string.text_all)) },
            )
        }
        items(groups, key = { it.id }) { group ->
            FilterChip(
                selected = group.id == selectedId, onClick = { onSelect(group.id) },
                label = { Text(group.name, maxLines = 1, overflow = TextOverflow.Ellipsis) },
            )
        }
    }
}

@Composable
internal fun ManageForumGroups(
    groups: List<ForumGroup>,
    available: List<GroupForum>,
    onSave: (String?, String, List<GroupForum>) -> Unit,
    onDelete: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    var editingId by rememberSaveable { mutableStateOf<String?>(null) }
    var creating by rememberSaveable { mutableStateOf(false) }
    val editing = groups.firstOrNull { it.id == editingId }
    if (creating || editing != null) {
        ForumGroupEditor(
            groups, available, editing,
            onDismiss = {
                creating = false
                editingId = null
            },
            onSave = { name, forums ->
                onSave(editing?.id, name, forums)
                creating = false
                editingId = null
            },
            onDelete = editing?.let { group ->
                {
                    onDelete(group.id)
                    editingId = null
                }
            },
        )
    } else {
        AlertDialog(
            onDismissRequest = onDismiss,
            title = { Text(stringResource(R.string.forum_groups_manage)) },
            text = {
                LazyColumn(Modifier.heightIn(max = 340.dp)) {
                    if (groups.isEmpty()) item { Text(stringResource(R.string.forum_groups_empty)) }
                    items(groups, key = { it.id }) { group ->
                        ListItem(
                            modifier = Modifier.clickable { editingId = group.id },
                            headlineContent = { Text(group.name, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                            supportingContent = { Text(stringResource(R.string.forum_group_count, group.forums.size)) },
                        )
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { creating = true }, shapes = ButtonDefaults.shapes()) {
                    Text(stringResource(R.string.forum_group_new))
                }
            },
            dismissButton = {
                TextButton(onClick = onDismiss, shapes = ButtonDefaults.shapes()) {
                    Text(stringResource(R.string.btn_close))
                }
            },
        )
    }
}

@Composable
private fun ForumGroupEditor(
    groups: List<ForumGroup>,
    available: List<GroupForum>,
    group: ForumGroup?,
    onDismiss: () -> Unit,
    onSave: (String, List<GroupForum>) -> Unit,
    onDelete: (() -> Unit)?,
) {
    var name by rememberSaveable(group?.id) { mutableStateOf(group?.name.orEmpty()) }
    var query by rememberSaveable(group?.id) { mutableStateOf("") }
    var selected by rememberSaveable(group?.id) { mutableStateOf(group?.forums.orEmpty().map { it.id }.toLongArray()) }
    var confirmingDelete by rememberSaveable(group?.id) { mutableStateOf(false) }
    val choices = remember(available, group) { (available + group?.forums.orEmpty()).distinctBy { it.id } }
    val visible = remember(choices, query) { choices.filter { it.name.contains(query.trim(), ignoreCase = true) } }
    val selection = remember(selected) { selected.toSet() }
    val valid = ForumGroups.validName(name, group?.id, groups)

    if (confirmingDelete && onDelete != null) {
        AlertDialog(
            onDismissRequest = { confirmingDelete = false },
            title = { Text(stringResource(R.string.forum_group_delete_confirm)) },
            text = { Text(group?.name.orEmpty()) },
            confirmButton = { TextButton(onClick = onDelete) { Text(stringResource(R.string.title_delete)) } },
            dismissButton = {
                TextButton(onClick = { confirmingDelete = false }) { Text(stringResource(R.string.button_cancel)) }
            },
        )
        return
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(if (group == null) R.string.forum_group_new else R.string.forum_group_edit)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { if (it.length <= ForumGroups.MAX_NAME_LENGTH) name = it },
                    label = { Text(stringResource(R.string.forum_group_name)) },
                    singleLine = true,
                    isError = name.isNotBlank() && !valid,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = query, onValueChange = { query = it },
                    label = { Text(stringResource(R.string.forum_group_search)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                LazyColumn(Modifier.weight(1f, fill = false).heightIn(max = 300.dp)) {
                    if (visible.isEmpty()) item {
                        Text(stringResource(R.string.forum_group_no_matches), Modifier.padding(vertical = 8.dp))
                    }
                    items(visible, key = { it.id }) { forum ->
                        val checked = forum.id in selection
                        ListItem(
                            modifier = Modifier.toggleable(checked, role = Role.Checkbox, onValueChange = {
                                selected = if (it) selected + forum.id else selected.filterNot { id -> id == forum.id }.toLongArray()
                            }),
                            headlineContent = { Text(forum.name, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                            leadingContent = { Checkbox(checked, onCheckedChange = null) },
                        )
                    }
                }
                if (onDelete != null) TextButton(onClick = { confirmingDelete = true }) {
                    Text(stringResource(R.string.forum_group_delete))
                }
            }
        },
        confirmButton = {
            TextButton(enabled = valid, onClick = { onSave(name, choices.filter { it.id in selection }) },
                shapes = ButtonDefaults.shapes()) { Text(stringResource(R.string.forum_group_save)) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, shapes = ButtonDefaults.shapes()) { Text(stringResource(R.string.button_cancel)) }
        },
    )
}
