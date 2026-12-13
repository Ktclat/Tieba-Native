@file:OptIn(androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class)

package com.huanchengfly.tieba.post.ui.page.subposts

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.res.vectorResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.util.fastForEachIndexed
import com.huanchengfly.tieba.post.toastShort
import com.huanchengfly.tieba.post.R
import com.huanchengfly.tieba.post.api.models.protos.SubPostList
import com.huanchengfly.tieba.post.api.models.protos.User
import com.huanchengfly.tieba.post.arch.ImmutableHolder
import com.huanchengfly.tieba.post.arch.collectPartialAsState
import com.huanchengfly.tieba.post.arch.pageViewModel
import com.huanchengfly.tieba.post.arch.wrapImmutable
import com.huanchengfly.tieba.post.ui.common.LocalContentBlockRules
import com.huanchengfly.tieba.post.ui.common.theme.compose.LocalDisplayPreferences
import com.huanchengfly.tieba.post.ui.common.PicContentRender
import com.huanchengfly.tieba.post.ui.common.TextContentRender
import com.huanchengfly.tieba.post.ui.page.LocalNavigator
import com.huanchengfly.tieba.post.ui.page.ProvideNavigator
import com.huanchengfly.tieba.post.ui.page.destinations.LoginPageDestination
import com.huanchengfly.tieba.post.ui.page.destinations.CopyTextDialogPageDestination
import com.huanchengfly.tieba.post.ui.page.destinations.ThreadPageDestination
import com.huanchengfly.tieba.post.ui.page.destinations.UserProfilePageDestination
import com.huanchengfly.tieba.post.ui.page.reply.ReplyArgs
import com.huanchengfly.tieba.post.ui.page.reply.InlineReplyComposer
import com.huanchengfly.tieba.post.ui.page.reply.hasValidTarget
import com.huanchengfly.tieba.post.ui.page.thread.CommentHeader
import com.huanchengfly.tieba.post.ui.page.thread.CommentDivider
import com.huanchengfly.tieba.post.ui.page.thread.CommentLayout
import com.huanchengfly.tieba.post.ui.page.thread.CommentLongClickMenu
import com.huanchengfly.tieba.post.ui.page.thread.CommentMetadata
import com.huanchengfly.tieba.post.ui.page.thread.DiscussionRole
import com.huanchengfly.tieba.post.ui.page.thread.PostAgreeBtn
import com.huanchengfly.tieba.post.ui.page.thread.PostCard
import com.huanchengfly.tieba.post.ui.page.thread.ThreadFloatingActions
import com.huanchengfly.tieba.post.ui.page.thread.rememberThreadActionScroll
import com.huanchengfly.tieba.post.ui.page.thread.threadActionsClearance
import com.huanchengfly.tieba.post.ui.page.thread.ReplyRecipient
import com.huanchengfly.tieba.post.ui.page.thread.commentDisplayName
import com.huanchengfly.tieba.post.ui.page.thread.commentMentionPortrait
import com.huanchengfly.tieba.post.ui.page.thread.blocksAuthor
import com.huanchengfly.tieba.post.ui.page.thread.blocksFloor
import com.huanchengfly.tieba.post.ui.page.thread.blocksNestedReply
import com.huanchengfly.tieba.post.ui.page.thread.visibleReplyBody
import com.huanchengfly.tieba.post.ui.page.thread.splitDirectedReply
import com.huanchengfly.tieba.post.ui.widgets.compose.FilteredPageNotice
import com.huanchengfly.tieba.post.ui.widgets.compose.BlockedDestination
import com.huanchengfly.tieba.post.ui.widgets.compose.BlockTip
import com.huanchengfly.tieba.post.ui.widgets.compose.BlockableContent
import com.huanchengfly.tieba.post.ui.widgets.compose.ConfirmDialog
import com.huanchengfly.tieba.post.ui.widgets.compose.LazyLoad
import com.huanchengfly.tieba.post.ui.widgets.compose.LoadMoreLayout
import com.huanchengfly.tieba.post.ui.widgets.compose.MyLazyColumn
import com.huanchengfly.tieba.post.ui.widgets.compose.MyScaffold
import com.huanchengfly.tieba.post.ui.widgets.compose.TitleCentredToolbar
import com.huanchengfly.tieba.post.ui.widgets.compose.rememberDialogState
import com.huanchengfly.tieba.post.ui.widgets.compose.rememberMenuState
import com.huanchengfly.tieba.post.ui.widgets.compose.states.StateScreen
import com.huanchengfly.tieba.post.utils.AccountUtil.LocalAccount
import com.huanchengfly.tieba.post.utils.TiebaUtil
import com.huanchengfly.tieba.post.utils.appPreferences
import com.ramcosta.composedestinations.annotation.Destination
import com.ramcosta.composedestinations.navigation.DestinationsNavigator
import kotlinx.collections.immutable.persistentListOf
import kotlinx.coroutines.launch

@Destination
@Composable
fun SubPostsPage(
    navigator: DestinationsNavigator,
    threadId: Long,
    forumId: Long = 0L,
    postId: Long = 0L,
    subPostId: Long = 0L,
    loadFromSubPost: Boolean = false,
    viewModel: SubPostsViewModel = pageViewModel()
) {
    ProvideNavigator(navigator) {
        SubPostsContent(
            viewModel = viewModel,
            forumId = forumId,
            threadId = threadId,
            postId = postId,
            subPostId = subPostId,
            loadFromSubPost = loadFromSubPost,
            onNavigateUp = { navigator.navigateUp() }
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun SubPostsContent(
    viewModel: SubPostsViewModel,
    forumId: Long,
    threadId: Long,
    postId: Long,
    subPostId: Long = 0L,
    loadFromSubPost: Boolean = false,
    onNavigateUp: () -> Unit = {},
) {
    val navigator = LocalNavigator.current
    val account = LocalAccount.current
    val context = LocalContext.current

    LazyLoad(key = viewModel, loaded = viewModel.initialized) {
        viewModel.send(
            SubPostsUiIntent.Load(
                forumId,
                threadId,
                postId,
                subPostId.takeIf { loadFromSubPost } ?: 0L
            )
        )
    }

    val isRefreshing by viewModel.uiState.collectPartialAsState(
        prop1 = SubPostsUiState::isRefreshing,
        initial = false
    )
    val isLoading by viewModel.uiState.collectPartialAsState(
        prop1 = SubPostsUiState::isLoading,
        initial = false
    )
    val anti by viewModel.uiState.collectPartialAsState(
        prop1 = SubPostsUiState::anti,
        initial = null
    )
    val forum by viewModel.uiState.collectPartialAsState(
        prop1 = SubPostsUiState::forum,
        initial = null
    )
    val thread by viewModel.uiState.collectPartialAsState(
        prop1 = SubPostsUiState::thread,
        initial = null
    )
    val post by viewModel.uiState.collectPartialAsState(
        prop1 = SubPostsUiState::post,
        initial = null
    )
    val postContentRenders by viewModel.uiState.collectPartialAsState(
        prop1 = SubPostsUiState::postContentRenders,
        initial = persistentListOf()
    )
    val subPosts by viewModel.uiState.collectPartialAsState(
        prop1 = SubPostsUiState::subPosts,
        initial = persistentListOf()
    )
    val currentPage by viewModel.uiState.collectPartialAsState(
        prop1 = SubPostsUiState::currentPage,
        initial = 1
    )
    val totalCount by viewModel.uiState.collectPartialAsState(
        prop1 = SubPostsUiState::totalCount,
        initial = 0
    )
    val hasMore by viewModel.uiState.collectPartialAsState(
        prop1 = SubPostsUiState::hasMore,
        initial = true
    )

    val rules = LocalContentBlockRules.current
    val blockedParent = remember(rules, forum, thread, post, postContentRenders) {
        rules.blocksForum(forum?.get { name }) || rules.blocksForum(thread?.get { forumName }) ||
            rules.blocksForum(thread?.get { forumInfo?.name }) || rules.blocksAuthor(thread?.get { author }) ||
            post?.get { rules.blocksFloor(this, postContentRenders) } == true
    }
    if (blockedParent) {
        BlockedDestination(onBack = onNavigateUp)
        return
    }
    val hideBlocked = LocalDisplayPreferences.current.hideBlockedContent
    val visibleReplies = remember(rules, subPosts, hideBlocked) {
        if (!hideBlocked && rules.isEmpty) return@remember subPosts
        subPosts.mapNotNull { item ->
            val blocked = item.blocked || rules.blocksNestedReply(item.subPost.get { author }) {
                item.subPostContentRenders.visibleReplyBody()
            }
            when {
                blocked && hideBlocked -> null
                blocked != item.blocked -> item.copy(blocked = true)
                else -> item
            }
        }
    }
    val lazyListState = rememberLazyListState()

    val postedReplyId by viewModel.uiState.collectPartialAsState(SubPostsUiState::postedReplyId, initial = null)
    PositionSubPostOnOpen(lazyListState, postedReplyId ?: subPostId, visibleReplies)

    val confirmDeleteDialogState = rememberDialogState()
    var deleteSubPost by remember { mutableStateOf<ImmutableHolder<SubPostList>?>(null) }
    ConfirmDialog(
        dialogState = confirmDeleteDialogState,
        onConfirm = {
            if (deleteSubPost == null) {
                val isSelfPost = post?.get { author_id } == account?.uid?.toLongOrNull()
                viewModel.send(
                    SubPostsUiIntent.DeletePost(
                        forumId = forumId,
                        forumName = forum?.get { name }.orEmpty(),
                        threadId = threadId,
                        postId = postId,
                        deleteMyPost = isSelfPost,
                        tbs = anti?.get { tbs },
                    )
                )
            } else {
                val isSelfSubPost =
                    deleteSubPost!!.get { author_id } == account?.uid?.toLongOrNull()
                viewModel.send(
                    SubPostsUiIntent.DeletePost(
                        forumId = forumId,
                        forumName = forum?.get { name }.orEmpty(),
                        threadId = threadId,
                        postId = postId,
                        subPostId = deleteSubPost!!.get { id },
                        deleteMyPost = isSelfSubPost,
                        tbs = anti?.get { tbs },
                    )
                )
            }
        }
    ) {
        Text(
            text = stringResource(
                id = R.string.message_confirm_delete,
                if (deleteSubPost == null && post != null) stringResource(
                    id = R.string.tip_post_floor,
                    post!!.get { floor })
                else stringResource(id = R.string.this_reply)
            )
        )
    }

    val parentId = post?.get { id }?.takeIf { it > 0L } ?: postId
    val replyForumId = forum?.get { id }?.takeIf { it > 0L }
        ?: thread?.get { this.forumId }?.takeIf { it > 0L }
        ?: forumId
    val replyForumName = forum?.get { name }?.takeIf { it.isNotBlank() }
        ?: thread?.get { forumName }?.takeIf { it.isNotBlank() }
    var replyTarget by rememberSaveable(threadId) { mutableStateOf<ReplyArgs?>(null) }
    fun openReply(args: ReplyArgs) {
        if (args.hasValidTarget) replyTarget = args
        else context.toastShort(R.string.reply_missing_forum)
    }


    fun loadMoreReplies() {
        viewModel.send(SubPostsUiIntent.LoadMore(replyForumId, threadId, parentId, page = currentPage + 1))
    }

    val showReplyAction = !context.appPreferences.hideReply && post != null && replyForumId > 0L && replyForumName != null
    val actionScroll = rememberThreadActionScroll(postId)
    StateScreen(
        modifier = Modifier.fillMaxSize(),
        isEmpty = post == null && !isRefreshing,
        isError = false,
        isLoading = isRefreshing
    ) {
        MyScaffold(
            modifier = Modifier.fillMaxSize(),
            topBar = {
                SubPostsTopBar(post?.get { floor }, onNavigateUp) {
                    navigator.navigate(ThreadPageDestination(forumId = forumId, threadId = threadId, postId = postId))
                }
            },
            bottomBar = {
                replyTarget?.let { target ->
                    InlineReplyComposer(
                        target = target,
                        account = account,
                        tbs = anti?.get { tbs }?.takeIf { viewModel.uiState.value.loadedAccountId == account?.uid },
                        onLogin = { navigator.navigate(LoginPageDestination, onlyIfResumed = true) },
                        onDismiss = { replyTarget = null },
                    )
                }
            },
            floatingActionButton = {
                if (showReplyAction && replyTarget == null) ThreadFloatingActions(
                    signedIn = account != null,
                    scroll = actionScroll,
                    onClickReply = {
                        openReply(
                            ReplyArgs(
                                forumId = replyForumId,
                                forumName = replyForumName.orEmpty(),
                                threadId = threadId,
                                postId = parentId,
                                replyUserId = post?.get { author?.id?.takeIf { it > 0L } ?: author_id },
                                replyUserName = post?.get { author?.commentDisplayName(context) },
                                replyUserPortrait = post?.get { author?.commentMentionPortrait },
                            )
                        )
                    },
                )
            }
        ) { paddingValues ->
            LoadMoreLayout(
                modifier = Modifier.padding(paddingValues)
                    .then(if (replyTarget == null) Modifier.navigationBarsPadding() else Modifier)
                    .nestedScroll(actionScroll),
                isLoading = isLoading,
                onLoadMore = ::loadMoreReplies,
                loadEnd = !hasMore,
                lazyListState = lazyListState,
                isEmpty = visibleReplies.isEmpty() && (post == null || subPosts.isNotEmpty()),
            ) {
                MyLazyColumn(state = lazyListState, contentPadding = PaddingValues(bottom = if (replyTarget == null) threadActionsClearance(showReplyAction) else 0.dp)) {
                    item(key = "Post$postId") {
                        post?.let {
                            Column {
                                PostCard(
                                    postHolder = it,
                                    contentRenders = postContentRenders,
                                    discussionRole = DiscussionRole.ParentFloor,
                                    threadAuthorId = thread?.get { author?.id } ?: 0L,
                                    canDelete = { it.author_id == account?.uid?.toLongOrNull() },
                                    showSubPosts = false,
                                    onUserClick = {
                                        navigator.navigate(UserProfilePageDestination(it.id))
                                    },
                                    onAgree = {
                                        val hasAgreed = it.get { agree?.hasAgree == 1 }
                                        viewModel.send(
                                            SubPostsUiIntent.Agree(
                                                forumId,
                                                threadId,
                                                it.get { id },
                                                agree = !hasAgreed
                                            )
                                        )
                                    },
                                    onReplyClick = {
                                        openReply(
                                            ReplyArgs(
                                                forumId = replyForumId,
                                                forumName = replyForumName.orEmpty(),
                                                threadId = threadId,
                                                postId = parentId,
                                                replyUserId = it.author?.id?.takeIf { id -> id > 0L } ?: it.author_id.takeIf { id -> id > 0L },
                                                replyUserName = it.author?.commentDisplayName(context),
                                                replyUserPortrait = it.author?.commentMentionPortrait,
                                            )
                                        )
                                    },
                                    onMenuCopyClick = {
                                        navigator.navigate(
                                            CopyTextDialogPageDestination(it)
                                        )
                                    },
                                ) {
                                    deleteSubPost = null
                                    confirmDeleteDialogState.show()
                                }
                            }
                        }
                    }
                    stickyHeader(key = "SubPostsHeader") { SubPostsHeading(totalCount) }
                    if (visibleReplies.isEmpty() && subPosts.isNotEmpty()) {
                        item(key = "FilteredReplies") {
                            FilteredPageNotice(if (hasMore && !isLoading) ::loadMoreReplies else null)
                        }
                    }
                    itemsIndexed(visibleReplies, key = { _, item -> item.id }) { index, item ->
                        if (index > 0) CommentDivider(horizontalInset = 16.dp)
                        SubPostItem(
                            item = item,
                            canDelete = { it.author_id == account?.uid?.toLongOrNull() },
                            threadAuthorId = thread?.get { author?.id },
                            onUserClick = {
                                navigator.navigate(UserProfilePageDestination(it.id))
                            },
                            onAgree = { reply ->
                                val parentId = post?.get { id } ?: 0L
                                if (parentId > 0L) {
                                    viewModel.send(
                                        SubPostsUiIntent.Agree(
                                            forumId,
                                            threadId,
                                            postId = parentId,
                                            subPostId = reply.id,
                                            agree = reply.agree?.hasAgree != 1,
                                        )
                                    )
                                }
                            },
                            onReplyClick = {
                                openReply(
                                    ReplyArgs(
                                        forumId = replyForumId,
                                        forumName = replyForumName.orEmpty(),
                                        threadId = threadId,
                                        postId = parentId,
                                        subPostId = it.id,
                                        replyUserId = it.author?.id?.takeIf { id -> id > 0L } ?: it.author_id.takeIf { id -> id > 0L },
                                        replyUserName = it.author?.commentDisplayName(context),
                                        replyUserPortrait = it.author?.commentMentionPortrait,
                                    )
                                )
                            },
                            onMenuCopyClick = {
                                navigator.navigate(
                                    CopyTextDialogPageDestination(it)
                                )
//                                TiebaUtil.copyText(context, it)
                            },
                            onMenuDeleteClick = {
                                deleteSubPost = it.wrapImmutable()
                                confirmDeleteDialogState.show()
                            },
                        )
                    }
                }
            }
        }
    }
}

@Composable
internal fun SubPostsTopBar(floor: Int?, onNavigateUp: () -> Unit, onOpenThread: () -> Unit) {
    TitleCentredToolbar(
        title = {
            val title = floor?.let { stringResource(R.string.title_sub_posts, it) }
                ?: stringResource(R.string.title_sub_posts_default)
            Text(text = title, style = MaterialTheme.typography.titleLarge)
        },
        navigationIcon = {
            IconButton(onClick = onNavigateUp, shapes = IconButtonDefaults.shapes()) {
                Icon(ImageVector.vectorResource(R.drawable.ms_arrow_back), contentDescription = stringResource(R.string.button_back))
            }
        },
        actions = {
            IconButton(onClick = onOpenThread, shapes = IconButtonDefaults.shapes()) {
                Icon(ImageVector.vectorResource(R.drawable.ms_open_in_browser), contentDescription = stringResource(R.string.btn_open_origin_thread))
            }
        },
    )
}

@Composable
internal fun SubPostsHeading(totalCount: Int) {
    val colors = MaterialTheme.colorScheme
    Surface(modifier = Modifier.fillMaxWidth(), color = colors.surface) {
        Text(
            text = stringResource(R.string.title_sub_posts_header, totalCount),
            style = MaterialTheme.typography.titleMedium,
            color = colors.onSurface,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp).semantics { heading() },
        )
    }
}

@Composable
internal fun PositionSubPostOnOpen(list: LazyListState, targetId: Long, replies: List<SubPostItemData>) {
    var located by rememberSaveable(targetId) { mutableStateOf(false) }
    val replyIndex = remember(targetId, replies) {
        if (targetId > 0L) replies.indexOfFirst { it.id == targetId } else -1
    }
    LaunchedEffect(list, targetId, replyIndex) {
        if (!located && replyIndex >= 0) {
            val index = replyIndex + 2 // Parent floor and pinned replies heading.
            list.scrollToItem(index)
            val heading = list.layoutInfo.visibleItemsInfo.firstOrNull { it.key == "SubPostsHeader" }
            if (heading != null) list.scrollToItem(index, -heading.size)
            located = true
        }
    }
}

@Composable
internal fun SubPostItem(
    item: SubPostItemData,
    threadAuthorId: Long? = null,
    canDelete: (SubPostList) -> Boolean = { false },
    onUserClick: (User) -> Unit = {},
    onAgree: (SubPostList) -> Unit = {},
    onReplyClick: (SubPostList) -> Unit = {},
    onMenuCopyClick: ((String) -> Unit)? = null,
    onMenuDeleteClick: ((SubPostList) -> Unit)? = null,
) {
    val (subPost, contentRenders, blocked) = item
    val context = LocalContext.current
    val navigator = LocalNavigator.current
    val coroutineScope = rememberCoroutineScope()
    val hasAgreed = remember(subPost) {
        subPost.get { agree?.hasAgree == 1 }
    }
    val agreeNum = remember(subPost) {
        subPost.get { agree?.diffAgreeNum ?: 0L }
    }
    val menuState = rememberMenuState()
    val directed = remember(contentRenders) {
        (contentRenders.firstOrNull() as? TextContentRender)?.text?.splitDirectedReply()
    }
    val rowPadding = Modifier.fillMaxWidth().padding(start = 24.dp, end = 16.dp, top = 12.dp, bottom = 12.dp)
    BlockableContent(
        blocked = blocked,
        blockedTip = { BlockTip(text = { Text(text = stringResource(id = R.string.tip_blocked_sub_post)) }) },
        modifier = rowPadding,
    ) {
        CommentLongClickMenu(
            phraseSource = { contentRenders.visibleReplyBody() },
            modifier = Modifier.fillMaxWidth(),
            menuState = menuState,
            indication = null,
            menuContent = {
                if (!context.appPreferences.hideReply) {
                    DropdownMenuItem(
                        text = { Text(text = stringResource(id = R.string.btn_reply)) },
                        onClick = {
                            onReplyClick(subPost.get())
                            menuState.expanded = false
                        }
                    )
                }
                if (onMenuCopyClick != null) {
                    DropdownMenuItem(
                        text = { Text(text = stringResource(id = R.string.menu_copy)) },
                        onClick = {
                            onMenuCopyClick(contentRenders.joinToString("\n") { it.toString() })
                            menuState.expanded = false
                        }
                    )
                }
                DropdownMenuItem(
                    text = { Text(text = stringResource(id = R.string.title_report)) },
                    onClick = {
                        coroutineScope.launch {
                            TiebaUtil.reportPost(context, navigator, subPost.get { id }.toString())
                        }
                        menuState.expanded = false
                    }
                )
                if (canDelete(subPost.get()) && onMenuDeleteClick != null) {
                    DropdownMenuItem(
                        text = { Text(text = stringResource(id = R.string.title_delete)) },
                        onClick = {
                            onMenuDeleteClick(subPost.get())
                            menuState.expanded = false
                        }
                    )
                }
            },
            onClick = { onReplyClick(subPost.get()) }.takeUnless { context.appPreferences.hideReply }
        ) {
            CommentLayout(
                modifier = rowPadding,
                header = {
                    CommentHeader(
                        author = subPost.get { author },
                        threadAuthorId = threadAuthorId,
                        time = null,
                        showMetadata = false,
                        onUserClick = onUserClick,
                        recipient = if (directed != null) { { ReplyRecipient(directed) } } else null,
                        action = if (item.id > 0) {
                            {
                                PostAgreeBtn(
                                    hasAgreed = hasAgreed,
                                    agreeNum = agreeNum,
                                    onClick = { onAgree(subPost.get()) },
                                )
                            }
                        } else null,
                    )
                },
            ) {
                contentRenders.fastForEachIndexed { index, render ->
                    if (index == 0 && directed != null) {
                        if (directed.body.isNotEmpty()) TextContentRender(directed.body).Render()
                    } else if (render is PicContentRender) {
                        render.NestedPicture(compact = false)
                    } else {
                        render.Render()
                    }
                }
                CommentMetadata(
                    time = subPost.get { time.toLong() },
                    ipAddress = subPost.get { author?.ip_address },
                )
            }
        }
    }
}
