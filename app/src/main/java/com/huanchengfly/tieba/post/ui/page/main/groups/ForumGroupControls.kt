@file:OptIn(
    androidx.compose.material3.ExperimentalMaterial3Api::class,
    androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class,
)

package com.huanchengfly.tieba.post.ui.page.main.groups

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.res.vectorResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.huanchengfly.tieba.post.R
import com.huanchengfly.tieba.post.ui.widgets.compose.BackNavigationIcon

@Composable
internal fun ForumGroupSelector(
    groups: List<ForumGroup>,
    selectedId: String?,
    onSelect: (String?) -> Unit,
    modifier: Modifier = Modifier,
) {
    if (groups.isEmpty()) return
    LazyRow(
        modifier = modifier.fillMaxWidth().selectableGroup(),
        contentPadding = PaddingValues(horizontal = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        item {
            GroupChip(stringResource(R.string.text_all), selected = selectedId == null) { onSelect(null) }
        }
        items(groups, key = { it.id }) { group ->
            GroupChip(group.name, selected = group.id == selectedId) { onSelect(group.id) }
        }
    }
}

@Composable
private fun GroupChip(label: String, selected: Boolean, onClick: () -> Unit) {
    FilterChip(
        selected = selected,
        onClick = onClick,
        label = { Text(label, maxLines = 1, overflow = TextOverflow.Ellipsis) },
        leadingIcon = if (selected) {
            { Icon(ImageVector.vectorResource(R.drawable.ms_check), null, Modifier.size(FilterChipDefaults.IconSize)) }
        } else null,
    )
}

@Composable
internal fun ManageForumGroups(
    groups: List<ForumGroup>,
    available: List<GroupForum>,
    onSave: (String?, String, List<GroupForum>) -> Unit,
    onDelete: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false,
            dismissOnClickOutside = false,
        ),
    ) {
        ForumGroupsScreen(groups, available, onSave, onDelete, onDismiss)
    }
}

@Composable
internal fun ForumGroupsScreen(
    groups: List<ForumGroup>,
    available: List<GroupForum>,
    onSave: (String?, String, List<GroupForum>) -> Unit,
    onDelete: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    var editingId by rememberSaveable { mutableStateOf<String?>(null) }
    var creating by rememberSaveable { mutableStateOf(false) }
    val editing = groups.firstOrNull { it.id == editingId }
    fun closeEditor() {
        creating = false
        editingId = null
    }
    if (creating || editing != null) {
        BackHandler { closeEditor() }
        ForumGroupEditor(
            groups, available, editing,
            onDismiss = ::closeEditor,
            onSave = { name, forums ->
                onSave(editing?.id, name, forums)
                closeEditor()
            },
            onDelete = editing?.let { group ->
                {
                    onDelete(group.id)
                    closeEditor()
                }
            },
        )
        return
    }

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.forum_groups_manage)) },
                navigationIcon = { BackNavigationIcon(onDismiss) },
            )
        },
        floatingActionButton = {
            val createLabel = stringResource(R.string.forum_group_new)
            ExtendedFloatingActionButton(
                onClick = { creating = true },
                icon = { Icon(ImageVector.vectorResource(R.drawable.ms_add), null) },
                text = { Text(createLabel) },
                modifier = Modifier.semantics { contentDescription = createLabel },
            )
        },
    ) { padding ->
        Box(Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.TopCenter) {
            LazyColumn(Modifier.widthIn(max = 600.dp).fillMaxWidth(), contentPadding = PaddingValues(bottom = 88.dp)) {
                if (groups.isEmpty()) item {
                    Text(
                        stringResource(R.string.forum_groups_empty),
                        Modifier.padding(16.dp),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                items(groups, key = { it.id }) { group ->
                    ListItem(
                        modifier = Modifier.clickable { editingId = group.id },
                        headlineContent = { Text(group.name, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                        supportingContent = { Text(stringResource(R.string.forum_group_count, group.forums.size)) },
                        trailingContent = { Icon(ImageVector.vectorResource(R.drawable.ms_chevron_right), null) },
                    )
                }
            }
        }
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
    }

    Scaffold(
        modifier = Modifier.fillMaxSize().imePadding(),
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        stringResource(if (group == null) R.string.forum_group_new else R.string.forum_group_edit),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                },
                navigationIcon = { BackNavigationIcon(onDismiss) },
                actions = {
                    Button(
                        onClick = { onSave(name, choices.filter { it.id in selection }) },
                        enabled = valid,
                        shapes = ButtonDefaults.shapes(),
                        modifier = Modifier.padding(end = 8.dp),
                    ) { Text(stringResource(R.string.forum_group_save)) }
                },
            )
        },
    ) { padding ->
        Box(Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.TopCenter) {
            Column(Modifier.widthIn(max = 600.dp).fillMaxSize()) {
                Column(Modifier.padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    val invalidName = name.isNotBlank() && !valid
                    OutlinedTextField(
                        value = name,
                        onValueChange = { if (it.length <= ForumGroups.MAX_NAME_LENGTH) name = it },
                        label = { Text(stringResource(R.string.forum_group_name)) },
                        singleLine = true,
                        isError = invalidName,
                        supportingText = if (invalidName) {
                            { Text(stringResource(R.string.forum_group_name_taken)) }
                        } else null,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    OutlinedTextField(
                        value = query, onValueChange = { query = it },
                        label = { Text(stringResource(R.string.forum_group_search)) },
                        leadingIcon = { Icon(ImageVector.vectorResource(R.drawable.ms_search), null) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Text(
                        stringResource(R.string.forum_group_selected_count, selection.size),
                        Modifier.padding(vertical = 4.dp),
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                HorizontalDivider()
                LazyColumn(Modifier.weight(1f).fillMaxWidth()) {
                    if (visible.isEmpty()) item {
                        Text(stringResource(R.string.forum_group_no_matches), Modifier.padding(16.dp))
                    }
                    items(visible, key = { it.id }) { forum ->
                        val checked = forum.id in selection
                        ListItem(
                            modifier = Modifier.toggleable(checked, role = Role.Checkbox, onValueChange = {
                                selected = if (it) selected + forum.id else selected.filterNot { id -> id == forum.id }.toLongArray()
                            }),
                            headlineContent = { Text(forum.name, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                            trailingContent = { Checkbox(checked, onCheckedChange = null) },
                        )
                    }
                    if (onDelete != null) item {
                        HorizontalDivider()
                        TextButton(onClick = { confirmingDelete = true }, modifier = Modifier.padding(horizontal = 8.dp)) {
                            Text(stringResource(R.string.forum_group_delete), color = MaterialTheme.colorScheme.error)
                        }
                    }
                }
            }
        }
    }
}
