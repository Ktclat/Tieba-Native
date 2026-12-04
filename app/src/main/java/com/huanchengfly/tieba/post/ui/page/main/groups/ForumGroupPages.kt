@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package com.huanchengfly.tieba.post.ui.page.main.groups

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.huanchengfly.tieba.post.R
import com.huanchengfly.tieba.post.arch.pageViewModel
import com.huanchengfly.tieba.post.toastShort
import com.huanchengfly.tieba.post.ui.models.rememberVisibleItems
import com.huanchengfly.tieba.post.ui.page.destinations.EditForumGroupPageDestination
import com.huanchengfly.tieba.post.ui.page.destinations.LoginPageDestination
import com.huanchengfly.tieba.post.ui.page.main.home.HomeUiIntent
import com.huanchengfly.tieba.post.ui.page.main.home.HomeViewModel
import com.huanchengfly.tieba.post.ui.widgets.compose.BackNavigationIcon
import com.huanchengfly.tieba.post.utils.AccountUtil.LocalAccount
import com.ramcosta.composedestinations.annotation.Destination
import com.ramcosta.composedestinations.navigation.DestinationsNavigator
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

@Destination
@Composable
fun ManageForumGroupsPage(navigator: DestinationsNavigator) {
    val account = LocalAccount.current
    ForumGroupsScreen(
        groups = ForumGroups.observe(account?.uid),
        onCreate = {
            if (account == null) navigator.navigate(LoginPageDestination) else navigator.navigate(EditForumGroupPageDestination())
        },
        onEdit = { navigator.navigate(EditForumGroupPageDestination(groupId = it.id)) },
        onDismiss = { navigator.navigateUp() },
    )
}

@Destination
@Composable
fun EditForumGroupPage(
    navigator: DestinationsNavigator,
    groupId: String? = null,
) {
    val context = LocalContext.current
    val owner = LocalAccount.current?.uid
    val groups = owner?.let { ForumGroups.observeLoaded(it) }
    val selected = groups?.firstOrNull { it.id == groupId }
    if (owner == null || groups == null || groupId != null && selected == null) {
        Scaffold(topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.forum_group_edit)) },
                navigationIcon = { BackNavigationIcon { navigator.navigateUp() } },
            )
        }) { padding ->
            Box(Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.Center) {
                when {
                    owner == null -> Text(stringResource(R.string.button_login))
                    groups == null -> CircularProgressIndicator()
                    else -> Text(stringResource(R.string.forum_group_missing))
                }
            }
        }
        return
    }

    val source: HomeViewModel = pageViewModel<HomeUiIntent, HomeViewModel>(listOf(HomeUiIntent.Refresh), key = owner)
    val state by source.uiState.collectAsStateWithLifecycle()
    val visibleForums = rememberVisibleItems(state.forums) { blocksForum(it.forumName) }
    val available = remember(visibleForums) {
        visibleForums.mapNotNull { forum ->
            forum.forumId.toLongOrNull()?.takeIf { it > 0L }?.let { GroupForum(it, forum.forumName) }
        }
    }
    var saving by remember(owner, groupId) { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    BackHandler(enabled = saving) {}

    fun saveAndReturn(action: suspend () -> Unit) {
        if (saving) return
        saving = true
        scope.launch {
            try {
                action()
                navigator.navigateUp()
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                context.toastShort(R.string.forum_group_save_failed)
            } finally {
                saving = false
            }
        }
    }

    ForumGroupEditor(
        groups = groups,
        available = available,
        group = selected,
        onDismiss = { if (!saving) navigator.navigateUp() },
        onSave = { name, members ->
            saveAndReturn { ForumGroups.save(context, owner, groupId, name, members) }
        },
        onDelete = groupId?.let { id -> { saveAndReturn { ForumGroups.delete(context, owner, id) } } },
        loading = state.isLoading,
        onRetry = state.error?.let { { source.send(HomeUiIntent.Refresh) } },
        saving = saving,
    )
}
