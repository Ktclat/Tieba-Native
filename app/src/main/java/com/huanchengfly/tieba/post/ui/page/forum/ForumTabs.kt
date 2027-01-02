package com.huanchengfly.tieba.post.ui.page.forum

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.width
import androidx.compose.ui.Alignment
import androidx.compose.foundation.layout.Box
import androidx.compose.material3.FilledTonalButton
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.res.vectorResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.dp
import com.huanchengfly.tieba.post.R

private val sortLabels = listOf(R.string.title_sort_by_reply, R.string.title_sort_by_send, R.string.forum_sort_follow, R.string.forum_sort_hot)

@Composable
internal fun ForumTabs(
    selectedPage: Int,
    sortType: Int,
    onPageSelected: (Int) -> Unit,
    onSortSelected: (Int) -> Unit,
    enabled: Boolean = true,
) {
    var sortMenuOpen by remember(selectedPage, enabled) { mutableStateOf(false) }
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        PrimaryTabRow(selectedTabIndex = selectedPage, modifier = Modifier.weight(1f), divider = {}) {
            Tab(
                selected = selectedPage == 0,
                onClick = { if (selectedPage != 0) onPageSelected(0) },
                enabled = enabled,
                unselectedContentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                text = { Text(stringResource(R.string.tab_forum_latest)) },
            )
            Tab(
                selected = selectedPage == 1,
                onClick = { if (selectedPage != 1) onPageSelected(1) },
                enabled = enabled,
                unselectedContentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                text = { Text(stringResource(R.string.tab_forum_good)) },
            )
        }
        Box(Modifier.padding(horizontal = 12.dp)) {
            val sort = stringResource(sortLabels.getOrElse(sortType) { sortLabels.first() })
            val sortAction = stringResource(R.string.forum_change_sort)
            val sortDescription = stringResource(R.string.search_current_sort, sort)
            val latest = selectedPage == 0
            FilledTonalButton(
                onClick = { sortMenuOpen = true },
                enabled = latest && enabled,
                contentPadding = PaddingValues(horizontal = 10.dp),
                modifier = Modifier.width(104.dp).semantics {
                    contentDescription = sortAction
                    if (latest) stateDescription = sortDescription
                },
            ) {
                Icon(ImageVector.vectorResource(R.drawable.ms_sort), null, Modifier.size(18.dp))
                val label = if (!latest) "排序" else when (sortType) {
                    1 -> "发帖"
                    2 -> "关注"
                    3 -> "热门"
                    else -> "回复"
                }
                Text(label, Modifier.padding(horizontal = 4.dp), maxLines = 1)
                Icon(ImageVector.vectorResource(R.drawable.ms_arrow_drop_down), null, Modifier.size(18.dp))
            }
            DropdownMenu(expanded = sortMenuOpen, onDismissRequest = { sortMenuOpen = false }) {
                sortLabels.forEachIndexed { value, label ->
                    DropdownMenuItem(
                        text = { Text(stringResource(label)) },
                        onClick = {
                            sortMenuOpen = false
                            if (sortType != value) onSortSelected(value)
                        },
                        modifier = Modifier.semantics { selected = sortType == value },
                        trailingIcon = {
                            if (sortType == value) Icon(ImageVector.vectorResource(R.drawable.ms_check), null)
                        },
                    )
                }
            }
        }
    }
}
