package com.huanchengfly.tieba.post.ui.page.reply

import androidx.compose.foundation.layout.Arrangement
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.foundation.layout.Column
import androidx.compose.ui.Alignment
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.vectorResource
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelStore
import com.huanchengfly.tieba.post.R
import com.huanchengfly.tieba.post.models.database.Account
import com.huanchengfly.tieba.post.repository.ReplySubmissionState

/** Composed in the reader’s bottom bar so the discussion remains scrollable while writing. */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun InlineReplyComposer(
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
    BackHandler { if (!sending) onDismiss() }
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainer,
        modifier = Modifier.fillMaxWidth().navigationBarsPadding().imePadding(),
    ) {
        Column {
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = .6f))
            if (account == null) {
                Row(
                    Modifier.fillMaxWidth().padding(start = 16.dp, end = 8.dp, top = 4.dp, bottom = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Button(onClick = onLogin, shapes = ButtonDefaults.shapes()) {
                        Text(stringResource(R.string.login_to_reply))
                    }
                    Spacer(Modifier.weight(1f))
                    IconButton(onClick = onDismiss, shapes = IconButtonDefaults.shapes()) {
                        Icon(ImageVector.vectorResource(R.drawable.ms_close), stringResource(R.string.reply_close_composer))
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
}
