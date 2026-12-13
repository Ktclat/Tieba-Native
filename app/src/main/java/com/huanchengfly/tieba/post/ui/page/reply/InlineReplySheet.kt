package com.huanchengfly.tieba.post.ui.page.reply

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.SheetValue
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelStore
import com.huanchengfly.tieba.post.R
import com.huanchengfly.tieba.post.models.database.Account
import com.huanchengfly.tieba.post.repository.ReplySubmissionState

/** The thread stays mounted behind the sheet, including its current scroll position. */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun InlineReplySheet(
    target: ReplyArgs,
    account: Account?,
    tbs: String?,
    onLogin: () -> Unit,
    onDismiss: () -> Unit,
) = key(target, account?.uid) {
    val store = remember { ViewModelStore() }
    val model = ViewModelProvider.create(store)[ReplyViewModel::class]
    DisposableEffect(store) {
        onDispose { store.clear() }
    }
    val submission by model.submission.collectAsState()
    val sending = submission is ReplySubmissionState.Sending
    val canDismiss by rememberUpdatedState(!sending)
    val sheetState = rememberModalBottomSheetState(
        skipPartiallyExpanded = true,
        confirmValueChange = { it != SheetValue.Hidden || canDismiss },
    )
    ModalBottomSheet(
        onDismissRequest = { if (canDismiss) onDismiss() },
        modifier = Modifier.imePadding(),
        sheetState = sheetState,
        sheetGesturesEnabled = !sending,
    ) {
        if (account == null) {
            Column(
                Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text(
                    target.replyUserName?.takeIf(String::isNotBlank)
                        ?.let { stringResource(R.string.hint_reply, it) }
                        ?: stringResource(R.string.title_reply),
                    style = MaterialTheme.typography.titleMedium,
                )
                Button(onClick = onLogin, shapes = ButtonDefaults.shapes()) {
                    Text(stringResource(R.string.login_to_reply))
                }
            }
        } else {
            ReplyPageContent(
                viewModel = model,
                onBack = onDismiss,
                forumId = target.forumId,
                forumName = target.forumName,
                threadId = target.threadId,
                postId = target.postId,
                subPostId = target.subPostId,
                replyUserId = target.replyUserId,
                replyUserName = target.replyUserName,
                replyUserPortrait = target.replyUserPortrait,
                tbs = tbs?.takeIf(String::isNotBlank) ?: account.tbs,
                accountId = account.uid,
                inline = true,
            )
        }
    }
}
