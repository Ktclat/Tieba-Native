@file:OptIn(androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class)

package com.huanchengfly.tieba.post.ui.page.thread


import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.AssistChipDefaults
import androidx.compose.material3.Button
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ButtonGroupDefaults
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.ProvideTextStyle
import androidx.compose.material3.SmallFloatingActionButton
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TonalToggleButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.pulltorefresh.PullToRefreshDefaults
import androidx.compose.material3.pulltorefresh.pullToRefresh
import androidx.compose.material3.pulltorefresh.rememberPullToRefreshState
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.res.vectorResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.util.fastForEach
import androidx.datastore.preferences.core.booleanPreferencesKey
import com.huanchengfly.tieba.post.LocalDestination
import com.huanchengfly.tieba.post.R
import com.huanchengfly.tieba.post.collectPreferenceAsState
import com.huanchengfly.tieba.post.dataStore
import com.huanchengfly.tieba.post.api.TiebaApi
import com.huanchengfly.tieba.post.api.booleanToString
import com.huanchengfly.tieba.post.api.models.protos.Post
import com.huanchengfly.tieba.post.api.models.protos.SimpleForum
import com.huanchengfly.tieba.post.api.models.protos.SubPostList
import com.huanchengfly.tieba.post.api.models.protos.ThreadInfo
import com.huanchengfly.tieba.post.api.models.protos.User
import com.huanchengfly.tieba.post.api.models.protos.displayPortrait
import com.huanchengfly.tieba.post.api.models.protos.plainText
import com.huanchengfly.tieba.post.api.retrofit.exception.TiebaApiException
import com.huanchengfly.tieba.post.api.retrofit.exception.getErrorMessage
import com.huanchengfly.tieba.post.arch.GlobalEvent
import com.huanchengfly.tieba.post.arch.ImmutableHolder
import com.huanchengfly.tieba.post.arch.collectPartialAsState
import com.huanchengfly.tieba.post.arch.onEvent
import com.huanchengfly.tieba.post.arch.onGlobalEvent
import com.huanchengfly.tieba.post.arch.pageViewModel
import com.huanchengfly.tieba.post.arch.wrapImmutable
import com.huanchengfly.tieba.post.repository.CloudChange
import com.huanchengfly.tieba.post.ui.page.settings.ConfirmCloudChange
import com.huanchengfly.tieba.post.models.ThreadHistoryInfoBean
import com.huanchengfly.tieba.post.models.database.History
import com.huanchengfly.tieba.post.toJson
import com.huanchengfly.tieba.post.toastShort
import com.huanchengfly.tieba.post.ui.common.PbContentRender
import com.huanchengfly.tieba.post.ui.common.PicContentRender
import com.huanchengfly.tieba.post.ui.common.TextContentRender
import com.huanchengfly.tieba.post.ui.page.offline.OfflineBody
import com.huanchengfly.tieba.post.ui.page.offline.OfflineFloor
import com.huanchengfly.tieba.post.ui.page.offline.OfflineReply
import com.huanchengfly.tieba.post.ui.page.offline.OfflineThread
import com.huanchengfly.tieba.post.ui.page.offline.OfflineThreads
import com.huanchengfly.tieba.post.ui.common.PbContentText
import com.huanchengfly.tieba.post.ui.common.ProvideCommentLinkColor
import com.huanchengfly.tieba.post.ui.page.thread.tabs.LocalThreadTabs
import com.huanchengfly.tieba.post.ui.page.thread.tabs.ThreadTab
import com.huanchengfly.tieba.post.ui.page.main.MainNavigationScrollState
import com.huanchengfly.tieba.post.ui.page.thread.tabs.ThreadTabsButton
import com.huanchengfly.tieba.post.ui.page.thread.tabs.TrackThreadTab
import com.huanchengfly.tieba.post.ui.page.thread.tabs.threadTabAnchorIndex
import com.huanchengfly.tieba.post.ui.page.thread.tabs.restoreThreadTabAnchor
import com.huanchengfly.tieba.post.ui.page.thread.tabs.withReadingPosition
import com.huanchengfly.tieba.post.ui.page.LocalNavigator
import com.huanchengfly.tieba.post.ui.page.ProvideNavigator
import com.huanchengfly.tieba.post.ui.page.destinations.LoginPageDestination
import com.huanchengfly.tieba.post.ui.page.destinations.CopyTextDialogPageDestination
import com.huanchengfly.tieba.post.ui.page.destinations.ForumPageDestination
import com.huanchengfly.tieba.post.ui.page.destinations.SubPostsPageDestination
import com.huanchengfly.tieba.post.ui.page.destinations.ThreadPageDestination
import com.huanchengfly.tieba.post.ui.page.destinations.UserProfilePageDestination
import com.huanchengfly.tieba.post.ui.page.user.UserProfileSwipePreview
import com.huanchengfly.tieba.post.ui.page.reply.ReplyArgs
import com.huanchengfly.tieba.post.ui.page.reply.InlineReplyComposer
import com.huanchengfly.tieba.post.ui.page.reply.hasValidTarget
import com.huanchengfly.tieba.post.ui.widgets.compose.Avatar
import com.huanchengfly.tieba.post.ui.widgets.compose.BackNavigationIcon
import com.huanchengfly.tieba.post.ui.common.LocalContentBlockRules
import com.huanchengfly.tieba.post.ui.common.theme.compose.LocalDisplayPreferences
import com.huanchengfly.tieba.post.ui.models.blocksOrigin
import com.huanchengfly.tieba.post.ui.widgets.compose.FilteredPageNotice
import com.huanchengfly.tieba.post.ui.widgets.compose.BlockedDestination
import com.huanchengfly.tieba.post.ui.widgets.compose.BlockTip
import com.huanchengfly.tieba.post.ui.widgets.compose.BlockableContent
import com.huanchengfly.tieba.post.ui.widgets.compose.Chip
import com.huanchengfly.tieba.post.ui.widgets.compose.ConfirmDialog
import com.huanchengfly.tieba.post.ui.widgets.compose.Container
import com.huanchengfly.tieba.post.ui.widgets.compose.ErrorScreen
import com.huanchengfly.tieba.post.ui.widgets.compose.LazyLoad
import com.huanchengfly.tieba.post.ui.widgets.compose.ListMenuItem
import com.huanchengfly.tieba.post.ui.widgets.compose.LoadMoreLayout
import com.huanchengfly.tieba.post.ui.widgets.compose.MyBackHandler
import com.huanchengfly.tieba.post.ui.widgets.compose.MyLazyColumn
import com.huanchengfly.tieba.post.ui.widgets.compose.MyScaffold
import com.huanchengfly.tieba.post.ui.widgets.compose.PromptDialog
import com.huanchengfly.tieba.post.ui.widgets.compose.QuotedThread
import com.huanchengfly.tieba.post.ui.widgets.compose.Sizes
import com.huanchengfly.tieba.post.ui.widgets.compose.StateIllustration
import com.huanchengfly.tieba.post.ui.widgets.compose.TextWithMinWidth
import com.huanchengfly.tieba.post.ui.widgets.compose.TipScreen
import com.huanchengfly.tieba.post.ui.widgets.compose.TitleCentredToolbar
import com.huanchengfly.tieba.post.ui.widgets.compose.VerticalGrid
import com.huanchengfly.tieba.post.ui.widgets.compose.rememberDialogState
import com.huanchengfly.tieba.post.ui.widgets.compose.rememberMenuState
import com.huanchengfly.tieba.post.ui.widgets.compose.states.StateScreen
import com.huanchengfly.tieba.post.utils.AccountUtil.LocalAccount
import com.huanchengfly.tieba.post.utils.HistoryUtil
import com.huanchengfly.tieba.post.utils.RecordBrowsingHistoryKey
import com.huanchengfly.tieba.post.utils.StringUtil
import com.huanchengfly.tieba.post.utils.StringUtil.getShortNumString
import com.huanchengfly.tieba.post.utils.TiebaUtil
import com.huanchengfly.tieba.post.utils.appPreferences
import com.ramcosta.composedestinations.annotation.DeepLink
import com.ramcosta.composedestinations.annotation.Destination
import com.ramcosta.composedestinations.navigation.DestinationsNavigator
import kotlin.math.max
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.serialization.Serializable

@Composable
fun PostAgreeBtn(
    hasAgreed: Boolean,
    agreeNum: Long,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val animatedColor by animateColorAsState(
        targetValue = if (hasAgreed) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
        animationSpec = MaterialTheme.motionScheme.fastEffectsSpec(),
        label = "postAgreeBtnColor"
    )
    TextButton(
        onClick = onClick,
        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
        modifier = modifier.sizeIn(minWidth = 48.dp, minHeight = 48.dp, maxWidth = 112.dp)
            .semantics { selected = hasAgreed },
        shapes = ButtonDefaults.shapes(),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Icon(
                imageVector = ImageVector.vectorResource(if (hasAgreed) R.drawable.ms_favorite_filled else R.drawable.ms_favorite),
                contentDescription = stringResource(id = R.string.title_agree),
                tint = animatedColor,
                modifier = Modifier.size(16.dp)
            )
            if (agreeNum > 0) {
                Text(
                    text = agreeNum.getShortNumString(),
                    color = animatedColor,
                    style = MaterialTheme.typography.labelMedium,
                    textAlign = TextAlign.Center,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
private fun ThreadMenuToggle(
    text: @Composable () -> Unit,
    checked: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: @Composable () -> Unit,
) {
    FilterChip(
        selected = checked,
        onClick = onClick,
        label = text,
        leadingIcon = icon,
        modifier = modifier,
        shape = MaterialTheme.shapes.large,
        colors = FilterChipDefaults.filterChipColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
        border = null,
    )
}

object ThreadPageFrom {
    const val FROM_FORUM = "forum"

    // 收藏
    const val FROM_STORE = "store_thread"
    const val FROM_PERSONALIZED = "personalized"
    const val FROM_HISTORY = "history"
    const val FROM_TABS = "tabs"
}

@Serializable
sealed interface ThreadPageExtra

@Serializable
data object ThreadPageNoExtra : ThreadPageExtra

@Serializable
data class ThreadPageFromTabsExtra(
    val scrollOffset: Int,
    val latest: Boolean,
    val floor: Int,
) : ThreadPageExtra

@Serializable
data class ThreadPageFromStoreExtra(
    val maxPid: Long,
    val maxFloor: Int,
) : ThreadPageExtra

@Composable
private fun ThreadLoadMoreIndicator(
    isLoading: Boolean,
    loadMoreEnd: Boolean,
    willLoad: Boolean,
    hasMore: Boolean,
) {
    Surface(
        shadowElevation = 2.dp,
        shape = RoundedCornerShape(100),
        color = MaterialTheme.colorScheme.secondaryContainer,
        contentColor = MaterialTheme.colorScheme.onSurface
    ) {
        Row(
            modifier = Modifier
                .padding(10.dp)
                .animateContentSize(MaterialTheme.motionScheme.fastSpatialSpec()),
            verticalAlignment = Alignment.CenterVertically
        ) {
            ProvideTextStyle(value = MaterialTheme.typography.bodyMedium.copy(fontSize = 13.sp)) {
                when {
                    isLoading -> {
                        LoadingIndicator(
                            modifier = Modifier.size(24.dp),
                            color = MaterialTheme.colorScheme.primary
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = stringResource(id = R.string.text_loading),
                            modifier = Modifier.padding(horizontal = 8.dp)
                        )
                    }

                    loadMoreEnd -> {
                        Text(
                            text = stringResource(id = R.string.no_more),
                            modifier = Modifier.padding(horizontal = 8.dp)
                        )
                    }

                    hasMore -> {
                        Text(
                            text = if (willLoad) stringResource(id = R.string.release_to_load) else stringResource(
                                id = R.string.pull_to_load
                            ),
                            modifier = Modifier.padding(horizontal = 8.dp)
                        )
                    }

                    else -> {
                        Text(
                            text = if (willLoad) stringResource(id = R.string.release_to_load_latest_posts) else stringResource(
                                id = R.string.pull_to_load_latest_posts
                            ),
                            modifier = Modifier.padding(horizontal = 8.dp)
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class, ExperimentalMaterial3Api::class)
@Destination(
    deepLinks = [
        DeepLink(uriPattern = "tblite://thread/{threadId}"),
    ]
)
@Composable
fun ThreadPage(
    threadId: Long,
    navigator: DestinationsNavigator,
    forumId: Long? = null,
    postId: Long = 0,
    seeLz: Boolean = false,
    sortType: Int = 0,
    from: String = "",
    extra: ThreadPageExtra? = null,
    threadInfo: ThreadInfo? = null,
    scrollToReply: Boolean = false,
    viewModel: ThreadViewModel = pageViewModel(),
) {
    LazyLoad(loaded = viewModel.initialized) {
        viewModel.send(
            ThreadUiIntent.Init(
                threadId,
                forumId,
                postId,
                threadInfo,
                seeLz,
                sortType
            )
        )
        viewModel.send(
            ThreadUiIntent.Load(
                threadId,
                page = 0,
                postId = postId,
                forumId = forumId,
                seeLz = seeLz,
                sortType = sortType,
                from = from
            )
        )
        viewModel.initialized = true
    }
    val snackbarHostState = remember { SnackbarHostState() }
    val data by viewModel.uiState.collectPartialAsState(
        prop1 = ThreadUiState::data,
        initial = persistentListOf()
    )
    val author by viewModel.uiState.collectPartialAsState(
        prop1 = ThreadUiState::author,
        initial = null
    )
    val thread by viewModel.uiState.collectPartialAsState(
        prop1 = ThreadUiState::threadInfo,
        initial = null
    )
    val firstPost by viewModel.uiState.collectPartialAsState(
        prop1 = ThreadUiState::firstPost,
        initial = null
    )
    val forum by viewModel.uiState.collectPartialAsState(
        prop1 = ThreadUiState::forum,
        initial = null
    )
    val user by viewModel.uiState.collectPartialAsState(
        prop1 = ThreadUiState::user,
        initial = wrapImmutable(User())
    )
    val anti by viewModel.uiState.collectPartialAsState(
        prop1 = ThreadUiState::anti,
        initial = null
    )
    val firstPostContentRenders by viewModel.uiState.collectPartialAsState(
        prop1 = ThreadUiState::firstPostContentRenders,
        initial = persistentListOf()
    )
    val isRefreshing by viewModel.uiState.collectPartialAsState(
        prop1 = ThreadUiState::isRefreshing,
        initial = false
    )
    val isLoadingMore by viewModel.uiState.collectPartialAsState(
        prop1 = ThreadUiState::isLoadingMore,
        initial = false
    )
    val isError by viewModel.uiState.collectPartialAsState(
        prop1 = ThreadUiState::isError,
        initial = false
    )
    val error by viewModel.uiState.collectPartialAsState(
        prop1 = ThreadUiState::error,
        initial = null
    )
    val hasMore by viewModel.uiState.collectPartialAsState(
        prop1 = ThreadUiState::hasMore,
        initial = true
    )
    val nextPagePostId by viewModel.uiState.collectPartialAsState(
        prop1 = ThreadUiState::nextPagePostId,
        initial = 0L
    )
    val hasPrevious by viewModel.uiState.collectPartialAsState(
        prop1 = ThreadUiState::hasPrevious,
        initial = true
    )
    val currentPageMax by viewModel.uiState.collectPartialAsState(
        prop1 = ThreadUiState::currentPageMax,
        initial = 0
    )
    val totalPage by viewModel.uiState.collectPartialAsState(
        prop1 = ThreadUiState::totalPage,
        initial = 0
    )
    val isSeeLz by viewModel.uiState.collectPartialAsState(
        prop1 = ThreadUiState::seeLz,
        initial = seeLz
    )
    val curSortType by viewModel.uiState.collectPartialAsState(
        prop1 = ThreadUiState::sortType,
        initial = sortType
    )
    val isImmersiveMode by viewModel.uiState.collectPartialAsState(
        prop1 = ThreadUiState::isImmersiveMode,
        initial = false
    )
    val latestPosts by viewModel.uiState.collectPartialAsState(
        prop1 = ThreadUiState::latestPosts,
        initial = persistentListOf()
    )

    val rules = LocalContentBlockRules.current
    val topic = thread?.get() ?: threadInfo
    val blockedThread = remember(rules, forum, topic, author, firstPost) {
        rules.blocksForum(forum?.get { name }) || rules.blocksForum(topic?.forumName) ||
            rules.blocksForum(topic?.forumInfo?.name) || rules.blocksAuthor(author?.get()) ||
            rules.blocksAuthor(topic?.author) || rules.blocksAuthor(firstPost?.get { this.author })
    }
    val tabs = LocalThreadTabs.current
    if (blockedThread) {
        val saved = tabs?.find(threadId)
        LaunchedEffect(saved?.generation, rules, forum, topic, author, firstPost) {
            if (saved != null && tabs != null) {
                val forumName = listOf(forum?.get { name }, topic?.forumName, topic?.forumInfo?.name)
                    .firstOrNull { rules.blocksForum(it) }
                val blockedAuthor = listOf(author?.get(), topic?.author, firstPost?.get { this.author })
                    .firstOrNull { rules.blocksAuthor(it) }
                tabs.describe(saved.copy(
                    forumName = forumName ?: saved.forumName,
                    authorName = blockedAuthor?.name ?: saved.authorName,
                    authorAlias = blockedAuthor?.nameShow ?: saved.authorAlias,
                ), saved.generation)
            }
        }
        BlockedDestination(onBack = { navigator.navigateUp() }, message = stringResource(R.string.tip_blocked_thread))
        return
    }

    val hideBlocked = LocalDisplayPreferences.current.hideBlockedContent || isImmersiveMode
    val visibleFloors = remember(rules, data, hideBlocked) { rules.displayFloors(data, hideBlocked) }
    val visibleLatest = remember(rules, latestPosts, hideBlocked) { rules.displayFloors(latestPosts, hideBlocked) }
    val isEmpty by remember {
        derivedStateOf { data.isEmpty() && firstPost == null }
    }
    val enablePullRefresh by remember {
        derivedStateOf {
            hasPrevious || curSortType == ThreadSortType.SORT_TYPE_DESC
        }
    }
    val loadMoreEnd by remember {
        derivedStateOf {
            !hasMore && curSortType == ThreadSortType.SORT_TYPE_DESC
        }
    }
    val loadMorePreloadCount by remember {
        derivedStateOf {
            if (hasMore) {
                1
            } else {
                0
            }
        }
    }
    val isCollected = remember(thread) {
        thread?.get { collectStatus != 0 } == true
    }
    val hasThreadAgreed = remember(thread) {
        thread?.get { agree?.hasAgree == 1 } == true
    }
    val threadAgreeNum = remember(thread) {
        thread?.get { agree?.diffAgreeNum } ?: 0L
    }
    val threadTitle = remember(thread) {
        thread?.get { title } ?: ""
    }
    val curForumId = forum?.get { id }?.takeIf { it > 0 }
        ?: topic?.forumId?.takeIf { it > 0 }
        ?: forumId?.takeIf { it > 0 }
    val curForumName = forum?.get { name }?.takeIf { it.isNotBlank() }
        ?: topic?.forumInfo?.name?.takeIf { it.isNotBlank() }
        ?: topic?.forumName?.takeIf { it.isNotBlank() }
    val curTbs = remember(anti) { anti?.get { tbs } }
    val context = LocalContext.current
    val currentAccount = LocalAccount.current
    var replyTarget by rememberSaveable(threadId) { mutableStateOf<ReplyArgs?>(null) }
    fun openReply(args: ReplyArgs) {
        if (args.hasValidTarget) replyTarget = args
        else context.toastShort(R.string.reply_missing_forum)
    }

    var waitLoadSuccessAndScrollToFirstReply by remember { mutableStateOf(scrollToReply) }

    val lazyListState = key(threadId) { rememberLazyListState() }
    var menuOpen by rememberSaveable { mutableStateOf(false) }
    val bottomSheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val firstFloor = remember(firstPost) {
        firstPost?.get { ThreadFloorKey(id, floor) }?.takeIf { it.postId > 0L }
    }
    val tabAnchor = extra as? ThreadPageFromTabsExtra
    var restoringTab by rememberSaveable(threadId, postId) {
        mutableStateOf(from == ThreadPageFrom.FROM_TABS && postId > 0)
    }
    val currentTab = ThreadTab(
        threadId = threadId, title = threadTitle.ifBlank { threadInfo?.title.orEmpty() },
        forumName = curForumName ?: topic?.forumName.orEmpty(), forumId = curForumId,
        postId = postId, onlyAuthor = isSeeLz, sortType = curSortType,
        floor = tabAnchor?.floor ?: 0, scrollOffset = tabAnchor?.scrollOffset ?: 0, latest = tabAnchor?.latest == true,
        authorName = (author?.get() ?: topic?.author)?.name.orEmpty(),
        authorAlias = (author?.get() ?: topic?.author)?.nameShow.orEmpty(),
    )
    val recordTabPosition = !restoringTab && !isRefreshing && currentPageMax > 0
    TrackThreadTab(currentTab, lazyListState, firstFloor, recordPosition = recordTabPosition)
    LaunchedEffect(restoringTab, currentPageMax, isRefreshing, firstFloor, visibleFloors, visibleLatest, curSortType) {
        if (!restoringTab || currentPageMax <= 0 || isRefreshing || isEmpty) return@LaunchedEffect
        val replies = visibleFloors.map { it.post.get { id } }
        val latest = visibleLatest.map { it.post.get { id } }
        val descending = curSortType == ThreadSortType.SORT_TYPE_DESC
        val exact = threadTabAnchorIndex(postId, firstFloor?.postId, replies, latest, descending, tabAnchor?.latest == true)
        // A deleted or locally blocked anchor can disappear between visits. Resume at the
        // first reply of the page returned for that PID, or at the topic in an empty thread.
        val firstReply = (if (descending) latest.firstOrNull() else null) ?: replies.firstOrNull() ?: latest.firstOrNull()
        val index = exact ?: firstReply?.let {
            threadTabAnchorIndex(it, firstFloor?.postId, replies, latest, descending)
        } ?: 0
        lazyListState.restoreThreadTabAnchor(index, if (exact != null) tabAnchor?.scrollOffset ?: 0 else 0)
        restoringTab = false
    }
    val coroutineScope = rememberCoroutineScope()
    var savingOffline by remember(threadId) { mutableStateOf(false) }
    val historyOwner = HistoryUtil.owner(currentAccount?.uid)
    val recordBrowsing by context.dataStore.collectPreferenceAsState(RecordBrowsingHistoryKey, true)
    var previous by remember(threadId, currentAccount?.uid, recordBrowsing) {
        mutableStateOf<com.huanchengfly.tieba.post.ui.page.threadstore.FavoriteReadingPosition?>(null)
    }
    var historyReady by remember(threadId, currentAccount?.uid, recordBrowsing) { mutableStateOf(false) }
    LaunchedEffect(threadId, currentAccount?.uid, recordBrowsing) {
        if (recordBrowsing) {
            try {
                val last = HistoryUtil.latestThreadVisit(threadId.toString(), historyOwner)
                previous = com.huanchengfly.tieba.post.ui.page.threadstore.FavoriteReadingPosition.fromHistory(last?.extras)
            } catch (cancelled: kotlinx.coroutines.CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                previous = null
            }
        }
        historyReady = true
    }
    var findOpen by rememberSaveable(threadId) { mutableStateOf(false) }
    if (findOpen) {
        val entries = remember(firstPost, firstPostContentRenders, threadTitle, visibleFloors, visibleLatest, rules, curForumId) {
            buildList {
                add(ThreadFindEntry(firstPost?.get { id } ?: 0L, 1,
                    threadTitle + "\n" + firstPostContentRenders.visibleReplyBody()))
                for ((latest, floors) in listOf(false to visibleFloors, true to visibleLatest)) {
                    for (item in floors) {
                        if (item.blocked) continue
                        val post = item.post.get()
                        add(ThreadFindEntry(post.id, post.floor, item.contentRenders.visibleReplyBody(), latest = latest))
                        if (curForumId != null) for (reply in item.subPosts) {
                            val body = reply.subPostContent.visibleReplyBody()
                            if (!reply.blocked && !rules.blocksNestedReply(reply.author?.get()) { body }) {
                                add(ThreadFindEntry(post.id, post.floor, body, reply.id, latest))
                            }
                        }
                    }
                }
            }.distinctBy { it.postId to it.nestedId }
        }
        ThreadFindDialog(entries,
            resumeFloor = previous?.floor?.toInt(),
            onResume = {
                findOpen = false
                previous?.let { last ->
                    val target = nextReadingEntry(entries, last.postId, last.floor)
                    val index = target?.let {
                        threadTabAnchorIndex(it.postId, firstFloor?.postId, visibleFloors.map { row -> row.post.get { id } },
                            visibleLatest.map { row -> row.post.get { id } }, curSortType == ThreadSortType.SORT_TYPE_DESC, it.latest)
                    }
                    if (index != null) coroutineScope.launch { lazyListState.scrollToDiscussionItem(index) }
                    else {
                        waitLoadSuccessAndScrollToFirstReply = true
                        viewModel.send(ThreadUiIntent.Load(threadId, page = 0, postId = last.postId,
                            forumId = forumId, seeLz = isSeeLz, sortType = curSortType, from = ThreadPageFrom.FROM_HISTORY))
                    }
                }
            },
            onDismiss = { findOpen = false }) { result ->
            findOpen = false
            if (result.nestedId != null && curForumId != null) {
                navigator.navigate(SubPostsPageDestination(
                    threadId = threadId, forumId = curForumId, postId = result.postId,
                    subPostId = result.nestedId, loadFromSubPost = true,
                ))
            } else {
                val index = if (result.floor == 1 && result.postId == (firstFloor?.postId ?: 0L)) 0
                else threadTabAnchorIndex(
                    result.postId, firstFloor?.postId, visibleFloors.map { it.post.get { id } },
                    visibleLatest.map { it.post.get { id } }, curSortType == ThreadSortType.SORT_TYPE_DESC, result.latest,
                )
                if (index != null) coroutineScope.launch { lazyListState.restoreThreadTabAnchor(index, 0) }
            }
        }
    }
    fun closeBottomSheet() {
        coroutineScope.launch { bottomSheetState.hide() }.invokeOnCompletion {
            if (!bottomSheetState.isVisible) menuOpen = false
        }
    }

    viewModel.onEvent<ThreadUiEvent.ScrollToFirstReply> {
        if (from != ThreadPageFrom.FROM_TABS || !it.initial) lazyListState.scrollToDiscussionItem(1)
    }
    viewModel.onEvent<ThreadUiEvent.ScrollToLatestReply> {
        if (curSortType != ThreadSortType.SORT_TYPE_DESC) {
            lazyListState.scrollToDiscussionItem(2 + visibleFloors.size)
        } else {
            lazyListState.scrollToDiscussionItem(1)
        }
    }
    viewModel.onEvent<ThreadUiEvent.LoadSuccess> {
        val openingTab = from == ThreadPageFrom.FROM_TABS && it.postId == postId
        if (!openingTab && (it.page > 1 || waitLoadSuccessAndScrollToFirstReply)) {
            waitLoadSuccessAndScrollToFirstReply = false
            lazyListState.scrollToDiscussionItem(1)
        }
    }
    viewModel.onEvent<ThreadUiEvent.AddFavoriteSuccess> {
        snackbarHostState.showSnackbar(
            context.getString(R.string.message_add_favorite_success, it.floor)
        )
    }
    viewModel.onEvent<ThreadUiEvent.RemoveFavoriteSuccess> {
        snackbarHostState.showSnackbar(
            context.getString(R.string.message_remove_favorite_success)
        )
    }

    var markBeforeBack by rememberSaveable(threadId) { mutableStateOf<ThreadFloorKey?>(null) }
    fun leaveThread() {
        val position = if (isCollected) lazyListState.lastVisibleFloor(firstFloor) else null
        if (position == null) navigator.navigateUp() else markBeforeBack = position
    }
    MyBackHandler(
        enabled = isCollected && !menuOpen && replyTarget == null,
        currentScreen = ThreadPageDestination,
        onBack = ::leaveThread,
    )
    markBeforeBack?.let { position ->
        ThreadReadingMarkDialog(
            position = position,
            saveMark = { postIdToMark ->
                val response = TiebaApi.getInstance().addStoreFlow(threadId, postIdToMark).first()
                if (response.errorCode != 0) throw TiebaApiException(response)
                context.toastShort(R.string.message_update_collect_mark_success)
            },
            onDismiss = { markBeforeBack = null },
            onLeave = {
                markBeforeBack = null
                navigator.navigateUp()
            },
        )
    }

    val confirmDeleteDialogState = rememberDialogState()
    var deletePost by remember { mutableStateOf<ImmutableHolder<Post>?>(null) }
    ConfirmDialog(
        dialogState = confirmDeleteDialogState,
        onConfirm = {
            curForumId ?: return@ConfirmDialog
            if (deletePost == null) {
                val isSelfThread = author?.get { id } == user.get { id }
                viewModel.send(
                    ThreadUiIntent.DeleteThread(
                        forumId = curForumId,
                        forumName = curForumName.orEmpty(),
                        threadId = threadId,
                        deleteMyThread = isSelfThread,
                        tbs = curTbs
                    )
                )
            } else {
                val isSelfPost = deletePost!!.get { author_id } == user.get { id }
                viewModel.send(
                    ThreadUiIntent.DeletePost(
                        forumId = curForumId,
                        forumName = curForumName.orEmpty(),
                        threadId = threadId,
                        postId = deletePost!!.get { id },
                        deleteMyPost = isSelfPost,
                        tbs = curTbs
                    )
                )
            }
        }
    ) {
        Text(
            text = stringResource(
                id = R.string.message_confirm_delete,
                if (deletePost == null) stringResource(id = R.string.this_thread)
                else stringResource(id = R.string.tip_post_floor, deletePost!!.get { floor })
            )
        )
    }

    val jumpToPageDialogState = rememberDialogState()
    PromptDialog(
        onConfirm = {
            viewModel.send(
                ThreadUiIntent.Load(
                    threadId = threadId,
                    forumId = forum?.get { id } ?: forumId,
                    page = it.toIntOrNull()?.takeIf { page -> page in 1..totalPage } ?: return@PromptDialog,
                    seeLz = isSeeLz,
                    sortType = curSortType
                )
            )
        },
        dialogState = jumpToPageDialogState,
        onValueChange = { newVal, _ -> "^[0-9]*$".toRegex().matches(newVal) },
        title = { Text(text = stringResource(id = R.string.title_jump_page)) },
        content = {
            Text(
                text = stringResource(
                    id = R.string.tip_jump_page,
                    currentPageMax,
                    totalPage
                )
            )
        }
    )

    LaunchedEffect(Unit) {
        if (from == ThreadPageFrom.FROM_STORE && extra is ThreadPageFromStoreExtra && extra.maxPid != postId) {
            val result = snackbarHostState.showSnackbar(
                context.getString(R.string.message_store_thread_update, extra.maxFloor),
                context.getString(R.string.button_load_new),
                duration = SnackbarDuration.Long
            )
            if (result == SnackbarResult.ActionPerformed) {
                viewModel.send(
                    ThreadUiIntent.Load(
                        threadId,
                        page = 0,
                        postId = extra.maxPid,
                        forumId = forumId,
                        seeLz = seeLz,
                        sortType = sortType
                    )
                )
            }
        }
    }

    if (recordBrowsing && historyReady && threadTitle.isNotBlank()) {
        TrackThreadReadingPosition(threadId, lazyListState, firstFloor, onlyAuthor = isSeeLz) { position ->
            HistoryUtil.saveHistory(
                History(
                    title = threadTitle,
                    data = threadId.toString(),
                    type = HistoryUtil.TYPE_THREAD,
                    extras = ThreadHistoryInfoBean(
                        isSeeLz = isSeeLz,
                        pid = position.postId.toString(),
                        forumName = curForumName,
                        floor = position.floor.toString(),
                        replyCount = thread?.get { replyNum }?.takeIf { !isSeeLz && it > 0 },
                    ).toJson(),
                    avatar = StringUtil.getAvatarUrl(author?.get { commentAvatarPortrait }),
                    username = author?.get { commentDisplayName(context) },
                ),
                account = historyOwner,
            )
        }
    }

    val refreshPosts = {
            viewModel.send(
                ThreadUiIntent.LoadFirstPage(
                    threadId,
                    forumId,
                    isSeeLz,
                    curSortType
                )
            )
        }
    val pullRefreshState = rememberPullToRefreshState()

    @Composable
    fun PostCard(
        item: ImmutableHolder<Post>,
        contentRenders: ImmutableList<PbContentRender>,
        subPosts: ImmutableList<SubPostItemData>,
        blocked: Boolean,
    ) {
        PostCard(
            postHolder = item,
            contentRenders = contentRenders,
            subPosts = subPosts,
            threadAuthorId = author?.get { id } ?: 0L,
            blocked = blocked,
            canDelete = { it.author_id == user.get { id } },
            immersiveMode = isImmersiveMode,
            isCollected = { it.id == thread?.get { collectMarkPid.toLongOrNull() } },
            onUserClick = {
                navigator.navigate(UserProfilePageDestination(it.id))
            },
            onAgree = {
                val postHasAgreed =
                    item.get { agree?.hasAgree == 1 }
                viewModel.send(
                    ThreadUiIntent.AgreePost(
                        threadId = threadId,
                        postId = item.get { id },
                        agree = !postHasAgreed
                    )
                )
            },
            onSubPostAgree = { reply ->
                viewModel.send(
                    ThreadUiIntent.AgreePost(
                        threadId = threadId,
                        postId = item.get { id },
                        agree = reply.agree?.hasAgree != 1,
                        subPostId = reply.id,
                    )
                )
            },
            onReplyClick = {
                openReply(
                    ReplyArgs(
                        forumId = curForumId ?: 0,
                        forumName = curForumName.orEmpty(),
                        threadId = threadId,
                        postId = it.id,
                        replyUserId = it.author?.id?.takeIf { id -> id > 0L } ?: it.author_id.takeIf { id -> id > 0L },
                        replyUserName = it.author?.commentDisplayName(context),
                        replyUserPortrait = it.author?.commentMentionPortrait,
                    )
                )
            },
            onSubPostReplyClick = { post, subPost ->
                openReply(
                    ReplyArgs(
                        forumId = curForumId ?: 0,
                        forumName = curForumName.orEmpty(),
                        threadId = threadId,
                        postId = post.id,
                        subPostId = subPost.id,
                        replyUserId = subPost.author?.id?.takeIf { id -> id > 0L } ?: subPost.author_id.takeIf { id -> id > 0L },
                        replyUserName = subPost.author?.commentDisplayName(context),
                        replyUserPortrait = subPost.author?.commentMentionPortrait,
                    )
                )
            },
            onOpenSubPosts = {
                if (curForumId != null) {
                    navigator.navigate(
                        SubPostsPageDestination(
                            forumId = curForumId,
                            threadId = threadId,
                            postId = item.get { id },
                            subPostId = it,
                            loadFromSubPost = it > 0L
                        )
                    )
                }
            },
            onMenuCopyClick = {
                navigator.navigate(
                    CopyTextDialogPageDestination(it)
                )
            },
            onMenuFavoriteClick = {
                val isPostCollected =
                    it.id == thread?.get { collectMarkPid.toLongOrNull() }
                val fid = forum?.get { id } ?: forumId
                val tbs = anti?.get { tbs }
                if (fid != null) {
                    if (isPostCollected) {
                        viewModel.send(
                            ThreadUiIntent.RemoveFavorite(
                                threadId = threadId,
                                forumId = fid,
                                tbs = tbs
                            )
                        )
                    } else {
                        viewModel.send(
                            ThreadUiIntent.AddFavorite(
                                threadId = threadId,
                                postId = it.id,
                                floor = it.floor
                            )
                        )
                    }
                }
            },
            onMenuDeleteClick = {
                deletePost = it.wrapImmutable()
                confirmDeleteDialogState.show()
            },
        )
    }

    fun loadMorePosts() {
        if (isRefreshing || isLoadingMore) return
        if (hasMore) {
            viewModel.send(
                ThreadUiIntent.LoadMore(
                    threadId = threadId,
                    page = if (curSortType == ThreadSortType.SORT_TYPE_DESC) totalPage - currentPageMax
                    else currentPageMax + 1,
                    forumId = forumId,
                    postId = nextPagePostId,
                    seeLz = isSeeLz,
                    sortType = curSortType,
                    postIds = data.map { it.post.get { id } }
                )
            )
        } else if (data.isNotEmpty() && curSortType != ThreadSortType.SORT_TYPE_DESC) {
            viewModel.send(
                ThreadUiIntent.LoadLatestPosts(
                    threadId = threadId,
                    curLatestPostId = data.last().post.get { id },
                    forumId = curForumId,
                    seeLz = isSeeLz,
                    sortType = curSortType
                )
            )
        }
    }

    val foldReplies = LocalDisplayPreferences.current.foldReplies
    val folded = remember(foldReplies, visibleFloors, visibleLatest) {
        if (foldReplies) foldedReplies(visibleFloors + visibleLatest) else emptyMap()
    }

    fun LazyListScope.replyFloors(posts: ImmutableList<PostItemData>, latest: Boolean = false) {
        itemsIndexed(
            items = posts,
            key = { _, item -> item.post.get { ThreadFloorKey(id, floor, latest) } },
            contentType = { _, _ -> "reply-floor" },
        ) { index, (post, blocked, renders, replies) ->
            Container {
                Column {
                    FloorDivider(posts.getOrNull(index - 1)?.post?.get(), post.get())
                    val reason = folded[post.get { id }]
                    var expanded by rememberSaveable(post.get { id }) { mutableStateOf(false) }
                    if (reason != null) {
                        TextButton(onClick = { expanded = !expanded }, modifier = Modifier.padding(horizontal = 16.dp)) {
                            Text("第 ${post.get { floor }} 楼 · $reason · " + if (expanded) "收起" else "展开")
                        }
                    }
                    if (reason == null || expanded) PostCard(post, renders, replies, blocked)
                }
            }
        }
    }

    fun LazyListScope.latestPosts(desc: Boolean) {
        if (visibleLatest.isNotEmpty()) {
            if (!desc) {
                item("LatestPostsTip") {
                    Container {
                        Text(
                            text = stringResource(id = R.string.below_is_latest_post),
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center,
                        )
                    }
                }
            }
            replyFloors(visibleLatest, latest = true)
            if (desc) {
                item("LatestPostsTip") {
                    Container {
                        Text(
                            text = stringResource(id = R.string.above_is_latest_post),
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center,
                        )
                    }
                }
            }
        }
    }

    val showReplyAction = !context.appPreferences.hideReply
    val swipeToAuthor by context.dataStore.collectPreferenceAsState(ThreadAuthorSwipeKey, true)
    val topicAuthorId = threadAuthorId(firstPost?.get(), topic, author?.get())
    var pendingPrivacy by remember(threadId, currentAccount?.uid) { mutableStateOf<CloudChange?>(null) }
    pendingPrivacy?.let { ConfirmCloudChange(it, { pendingPrivacy = null }) }
    val privacyPost = firstPost?.get { id }?.takeIf { it > 0 } ?: topic?.firstPostId?.takeIf { it > 0 }
    val profileAuthor = listOfNotNull(firstPost?.get()?.author, topic?.author, author?.get())
        .firstOrNull { it.id == topicAuthorId }
    val previewName = profileAuthor?.commentDisplayName(context)
    val previewPortrait = profileAuthor?.let { it.portraith.ifBlank { it.portrait } }
    val foreground = LocalDestination.current?.baseRoute == ThreadPageDestination.baseRoute
    val actionScroll = rememberThreadActionScroll(threadId)
    val hideTopAction by context.dataStore.collectPreferenceAsState(booleanPreferencesKey(HIDE_THREAD_TOP_ACTION), false)
    ProvideNavigator(navigator = navigator) {
        ThreadAuthorSwipeArea(
            authorId = topicAuthorId.takeIf { swipeToAuthor && !menuOpen && replyTarget == null },
            onOpen = { id, progress ->
                navigator.navigate(UserProfilePageDestination(
                    id, authorSwipeProgress = progress, previewName = previewName, previewPortrait = previewPortrait,
                ))
            },
            foreground = foreground,
            authorPreview = { UserProfileSwipePreview(previewName, previewPortrait) },
            modifier = Modifier.fillMaxSize(),
        ) {
            MyScaffold(
                snackbarHostState = snackbarHostState,
                topBar = {
                    ThreadTopBar(
                        forum = forum,
                        onBack = ::leaveThread,
                        actions = {
                            ThreadTabsButton(navigator, threadId, currentTab = {
                                if (recordTabPosition) currentTab.withReadingPosition(lazyListState, firstFloor) else currentTab
                            })
                        },
                        onMore = if (isEmpty) null else ({ menuOpen = true }),
                        onForumClick = {
                            val forumName = forum?.get { name }
                            if (forumName != null) navigator.navigate(
                                ForumPageDestination(
                                    forumName
                                )
                            )
                        }
                    )
                },
                bottomBar = {
                    replyTarget?.let { target ->
                        InlineReplyComposer(
                            target = target,
                            account = currentAccount,
                            tbs = curTbs.takeIf { user.get { id }.toString() == currentAccount?.uid },
                            onLogin = { navigator.navigate(LoginPageDestination, onlyIfResumed = true) },
                            onDismiss = { replyTarget = null },
                        )
                    }
                },
                floatingActionButton = {
                    if (!isEmpty && replyTarget == null) ThreadFloatingActions(
                        scroll = actionScroll,
                        signedIn = currentAccount != null,
                        onClickReply = if (showReplyAction) ({
                            openReply(
                                ReplyArgs(
                                    forumId = curForumId ?: 0,
                                    forumName = curForumName.orEmpty(),
                                    threadId = threadId,
                                )
                            )
                        }) else null,
                        onReturnToTopic = if (hideTopAction) null else ({
                            coroutineScope.launch { lazyListState.scrollToDiscussionItem(0) }
                        }),
                    )
                },
            ) { paddingValues ->
                if (menuOpen) {
                    ModalBottomSheet(
                        onDismissRequest = { menuOpen = false },
                        sheetState = bottomSheetState,
                        dragHandle = { ThreadMenuDragHandle() },
                    ) {
                        ThreadMenu(
                            hasAgreed = hasThreadAgreed,
                            agreeNum = threadAgreeNum,
                            isCollected = isCollected,
                            isImmersiveMode = isImmersiveMode,
                            isDesc = curSortType == ThreadSortType.SORT_TYPE_DESC,
                            canDelete = { author?.get { id } == user.get { id } },
                            onFindClick = {
                                closeBottomSheet()
                                findOpen = true
                            },
                            onPrivacy = if (topicAuthorId != null && topicAuthorId.toString() == currentAccount?.uid &&
                                curForumId != null && privacyPost != null) { hide ->
                                closeBottomSheet()
                                pendingPrivacy = CloudChange.Privacy(curForumId, threadId, privacyPost, hide)
                            } else null,
                            onSaveOfflineClick = firstPost?.get()?.takeUnless { savingOffline }?.let { topic ->
                                {
                                    closeBottomSheet()
                                    savingOffline = true
                                    val snapshot = OfflineThread(
                                        id = threadId,
                                        title = threadTitle,
                                        forum = curForumName.orEmpty(),
                                        savedAt = System.currentTimeMillis(),
                                        floors = buildList {
                                            add(OfflineFloor(1, author?.get()?.commentDisplayName(context).orEmpty(),
                                                firstPostContentRenders.toOfflineBody()))
                                            (visibleFloors + visibleLatest).filterNot { it.blocked }
                                                .distinctBy { it.post.get { id } }.forEach { item ->
                                                    val post = item.post.get()
                                                    if (post.id != topic.id) add(OfflineFloor(
                                                        number = post.floor,
                                                        author = post.author?.commentDisplayName(context).orEmpty(),
                                                        body = item.contentRenders.toOfflineBody(),
                                                        replies = item.subPosts.mapNotNull { reply ->
                                                            val body = reply.subPostContent.visibleReplyBody()
                                                            val user = reply.author?.get()
                                                            if (reply.blocked || rules.blocksNestedReply(user) { body }) null
                                                            else OfflineReply(user?.commentDisplayName(context).orEmpty(), reply.subPostContent.text,
                                                                reply.renders.toOfflineBody().mapNotNull { it.image })
                                                        },
                                                    ))
                                                }
                                        }.sortedBy { it.number },
                                    )
                                    coroutineScope.launch {
                                        val message = try {
                                            val missing = OfflineThreads.save(context, currentAccount?.uid, snapshot)
                                            if (missing == 0) context.getString(R.string.offline_saved)
                                            else context.getString(R.string.offline_saved_missing, missing)
                                        } catch (cancelled: CancellationException) {
                                            throw cancelled
                                        } catch (_: Exception) {
                                            context.getString(R.string.offline_save_failed)
                                        } finally {
                                            savingOffline = false
                                        }
                                        snackbarHostState.showSnackbar(message)
                                    }
                                }
                            },
                            onAgree = {
                                val firstPostId = thread?.get { firstPostId }?.takeIf { it > 0L }
                                    ?: firstPost?.get { id }?.takeIf { it > 0L }
                                if (firstPostId != null) {
                                    viewModel.send(ThreadUiIntent.AgreeThread(threadId, firstPostId, !hasThreadAgreed))
                                }
                            },
                            onCollectClick = {
                                if (isCollected) {
                                    val fid = forum?.get { id } ?: forumId
                                    val tbs = anti?.get { tbs }
                                    if (fid != null) {
                                        viewModel.send(
                                            ThreadUiIntent.RemoveFavorite(
                                                threadId,
                                                fid,
                                                tbs
                                            )
                                        )
                                    }
                                } else {
                                    val readItem = lazyListState.lastVisibleFloor(firstFloor)
                                    if (readItem != null) {
                                        viewModel.send(
                                            ThreadUiIntent.AddFavorite(
                                                threadId,
                                                readItem.postId,
                                                readItem.floor
                                            )
                                        )
                                    }
                                }
                                closeBottomSheet()
                            },
                            onImmersiveModeClick = {
                                if (!isImmersiveMode && !isSeeLz) {
                                    viewModel.send(
                                        ThreadUiIntent.LoadFirstPage(
                                            threadId,
                                            forumId,
                                            true,
                                            curSortType
                                        )
                                    )
                                }
                                viewModel.send(ThreadUiIntent.ToggleImmersiveMode(!isImmersiveMode))
                                closeBottomSheet()
                            },
                            onDescClick = {
                                viewModel.send(
                                    ThreadUiIntent.LoadFirstPage(
                                        threadId,
                                        forumId,
                                        isSeeLz,
                                        if (curSortType != ThreadSortType.SORT_TYPE_DESC) ThreadSortType.SORT_TYPE_DESC else ThreadSortType.SORT_TYPE_DEFAULT
                                    )
                                )
                                closeBottomSheet()
                            },
                            onJumpPageClick = {
                                closeBottomSheet()
                                jumpToPageDialogState.show()
                            },
                            onShareClick = {
                                TiebaUtil.shareText(
                                    context,
                                    "https://tieba.baidu.com/p/$threadId",
                                    threadTitle
                                )
                            },
                            onCopyLinkClick = {
                                TiebaUtil.copyText(
                                    context,
                                    "https://tieba.baidu.com/p/$threadId?see_lz=${isSeeLz.booleanToString()}"
                                )
                            },
                            onReportClick = {
                                val firstPostId =
                                    thread?.get { firstPostId }.takeIf { it != 0L }
                                        ?: firstPost?.get { id }
                                        ?: 0L
                                coroutineScope.launch {
                                    TiebaUtil.reportPost(
                                        context,
                                        navigator,
                                        firstPostId.toString()
                                    )
                                }
                            },
                            onDeleteClick = {
                                deletePost = null
                                confirmDeleteDialogState.show()
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 16.dp)
                        )
                    }
                }
                StateScreen(
                    modifier = Modifier.fillMaxSize().padding(paddingValues)
                        .then(if (replyTarget == null) Modifier.navigationBarsPadding() else Modifier)
                        .nestedScroll(actionScroll),
                    isEmpty = isEmpty,
                    isError = isError,
                    isLoading = isRefreshing,
                    errorScreen = {
                        error?.let {
                            val (e) = it
                            ErrorScreen(error = e)
                        }
                    },
                    onReload = {
                        viewModel.send(
                            ThreadUiIntent.Load(
                                threadId,
                                page = 0,
                                postId = postId,
                                forumId = forumId,
                                seeLz = seeLz,
                                sortType = sortType
                            )
                        )
                    }
                ) {
                    Box(
                        modifier = Modifier.fillMaxSize()
                            .pullToRefresh(
                                isRefreshing = isRefreshing, state = pullRefreshState,
                                enabled = enablePullRefresh, onRefresh = refreshPosts,
                            )
                    ) {
                        LoadMoreLayout(
                            isLoading = isLoadingMore,
                            onLoadMore = ::loadMorePosts,
                            loadEnd = loadMoreEnd,
                            indicator = { isLoading, loadMoreEnd, willLoad ->
                                ThreadLoadMoreIndicator(
                                    isLoading,
                                    loadMoreEnd,
                                    willLoad,
                                    hasMore
                                )
                            },
                            lazyListState = lazyListState,
                            isEmpty = visibleFloors.isEmpty(),
                            preloadCount = loadMorePreloadCount,
                        ) {
                            MyLazyColumn(
                                state = lazyListState,
                                modifier = Modifier.fillMaxWidth(),
                                contentPadding = PaddingValues(bottom = if (replyTarget == null) threadActionsClearance(showReplyAction, showReturnToTopic = !hideTopAction) else 0.dp),
                            ) {
                                item(key = FirstPostKey, contentType = "thread-topic") {
                                    val loadedPost = firstPost
                                    if (loadedPost != null) {
                                        Container {
                                            TopicSurface {
                                                PostCard(
                                                    postHolder = loadedPost,
                                                    contentRenders = firstPostContentRenders,
                                                    discussionRole = DiscussionRole.Topic,
                                                    threadTitle = threadTitle,
                                                    threadAuthorId = author?.get { id } ?: 0L,
                                                    canDelete = { it.author_id == user.get { id } },
                                                    immersiveMode = isImmersiveMode,
                                                    isCollected = {
                                                        it.id == thread?.get { collectMarkPid }
                                                            ?.toLongOrNull()
                                                    },
                                                    showSubPosts = false,
                                                    onUserClick = {
                                                        navigator.navigate(
                                                            UserProfilePageDestination(
                                                                it.id
                                                            )
                                                        )
                                                    },
                                                    onReplyClick = {
                                                        openReply(
                                                            ReplyArgs(
                                                                forumId = curForumId ?: 0,
                                                                forumName = curForumName.orEmpty(),
                                                                threadId = threadId,
                                                            )
                                                        )
                                                    },
                                                    onMenuCopyClick = {
                                                        navigator.navigate(
                                                            CopyTextDialogPageDestination(it)
                                                        )
                                                    },
                                                    onMenuFavoriteClick = {
                                                        viewModel.send(
                                                            ThreadUiIntent.AddFavorite(
                                                                threadId,
                                                                it.id,
                                                                it.floor
                                                            )
                                                        )
                                                    },
                                                ) {
                                                    deletePost = null
                                                    confirmDeleteDialogState.show()
                                                }

                                                thread?.getNullableImmutable { origin_thread_info }
                                                    .takeIf { thread?.get { is_share_thread } == 1 }
                                                    ?.takeUnless { rules.blocksOrigin(it.get()) }
                                                    ?.let {
                                                        QuotedThread(
                                                            thread = it,
                                                            onOpen = { id, fid ->
                                                                navigator.navigate(ThreadPageDestination(id, forumId = fid))
                                                            },
                                                            modifier = Modifier
                                                                .padding(horizontal = 16.dp)
                                                                .padding(bottom = 16.dp),
                                                        )
                                                    }

                                            }
                                        }
                                    } else if (threadTitle.isNotBlank()) {
                                        Container {
                                            TopicSurface {
                                                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                                    TopicHeadline(threadTitle)
                                                    if (!isImmersiveMode && author != null) {
                                                        CommentHeader(
                                                            author = author?.get(), threadAuthorId = author?.get { id },
                                                            time = thread?.get { createTime.toLong() }, onUserClick = {
                                                                navigator.navigate(UserProfilePageDestination(it.id))
                                                            },
                                                        )
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                                stickyHeader(key = "ThreadHeader") {
                                    Container {
                                        ThreadRepliesHeader(
                                            replyCount = ((thread?.get { replyNum } ?: 1) - 1).coerceAtLeast(0),
                                            seeLz = isSeeLz,
                                            onFilterChange = { onlyAuthor ->
                                                viewModel.send(
                                                    ThreadUiIntent.LoadFirstPage(
                                                        threadId = threadId, forumId = forumId,
                                                        seeLz = onlyAuthor, sortType = curSortType,
                                                    )
                                                )
                                            },
                                        )
                                    }
                                }
                                if (curSortType == ThreadSortType.SORT_TYPE_DESC) {
                                    latestPosts(true)
                                }
                                item(key = "LoadPreviousBtn") {
                                    if (hasPrevious && data.isNotEmpty()) {
                                        Container {
                                            TextButton(
                                                onClick = {
                                                    viewModel.send(
                                                        ThreadUiIntent.LoadPrevious(
                                                            threadId,
                                                            max(currentPageMax - 1, 1),
                                                            forumId,
                                                            postId = data
                                                                .first()
                                                                .post
                                                                .get { id },
                                                            seeLz = isSeeLz,
                                                            sortType = curSortType,
                                                            postIds = data.map { it.post.get { id } }
                                                        )
                                                    )
                                                },
                                                modifier = Modifier.fillMaxWidth(),
                                                shapes = ButtonDefaults.shapes(),
                                            ) {
                                                Icon(
                                                    imageVector = ImageVector.vectorResource(R.drawable.ms_align_vertical_top),
                                                    contentDescription = null,
                                                    modifier = Modifier.size(16.dp)
                                                )
                                                Spacer(modifier = Modifier.width(16.dp))
                                                Text(
                                                    text = stringResource(id = R.string.btn_load_previous)
                                                )
                                            }
                                        }
                                    }
                                }
                                if (!isRefreshing && visibleFloors.isEmpty() && visibleLatest.isEmpty() &&
                                    (data.isNotEmpty() || latestPosts.isNotEmpty())
                                ) {
                                    item(key = "FilteredReplies") {
                                        FilteredPageNotice(if (hasMore && !isLoadingMore) ::loadMorePosts else null)
                                    }
                                } else if (!isRefreshing && data.isEmpty() && latestPosts.isEmpty()) {
                                    item(key = "EmptyTip") {
                                        Container {
                                            TipScreen(
                                                title = { Text(stringResource(R.string.title_empty)) },
                                                image = {
                                                    StateIllustration(ImageVector.vectorResource(R.drawable.ms_chat))
                                                },
                                                actions = {
                                                    if (canReload) {
                                                        Button(onClick = { reload() }, shapes = ButtonDefaults.shapes()) {
                                                            Text(text = stringResource(id = R.string.btn_refresh))
                                                        }
                                                    }
                                                },
                                                modifier = Modifier.fillMaxSize(),
                                                scrollable = false
                                            )
                                        }
                                    }
                                } else {
                                    replyFloors(visibleFloors)
                                }
                                if (curSortType != ThreadSortType.SORT_TYPE_DESC) {
                                    latestPosts(false)
                                }
                            }
                        }

                        PullToRefreshDefaults.LoadingIndicator(
                            isRefreshing = isRefreshing,
                            state = pullRefreshState,
                            modifier = Modifier.align(Alignment.TopCenter),
                        )
                    }
                }
            }
        }
    }
}

@Composable
internal fun ThreadTopBar(
    forum: ImmutableHolder<SimpleForum>?,
    onBack: () -> Unit,
    onForumClick: () -> Unit,
    modifier: Modifier = Modifier,
    actions: @Composable () -> Unit = {},
    onMore: (() -> Unit)? = null,
) {
    TitleCentredToolbar(
        title = {
            forum?.let {
                if (forum.get { name }.isNotBlank()) {
                    AssistChip(
                        onClick = onForumClick,
                        label = {
                            Text(
                                stringResource(R.string.title_forum, it.get { name }),
                                maxLines = 1, overflow = TextOverflow.Ellipsis,
                            )
                        },
                        leadingIcon = {
                            Avatar(
                                data = it.get { avatar }, contentDescription = null,
                                modifier = Modifier.size(AssistChipDefaults.IconSize),
                            )
                        },
                        shape = MaterialTheme.shapes.large,
                        colors = AssistChipDefaults.assistChipColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                        border = null,
                    )
                }
            }
        },
        navigationIcon = {
            BackNavigationIcon(onBack)
        },
        actions = {
            actions()
            if (onMore != null) {
                IconButton(onClick = onMore, shapes = IconButtonDefaults.shapes()) {
                    Icon(
                        ImageVector.vectorResource(R.drawable.ms_more_vert),
                        stringResource(R.string.btn_more),
                    )
                }
            }
        },
        modifier = modifier
    )
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class, ExperimentalLayoutApi::class)
@Composable
internal fun ThreadRepliesHeader(replyCount: Int, seeLz: Boolean, onFilterChange: (Boolean) -> Unit) {
    val scheme = MaterialTheme.colorScheme
    Surface(color = scheme.surface) {
        FlowRow(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Text(
                text = stringResource(R.string.title_thread_header, replyCount.toString()),
                modifier = Modifier.align(Alignment.CenterVertically).semantics { heading() },
                style = MaterialTheme.typography.titleSmall,
            )
            Row(
                modifier = Modifier.selectableGroup(),
                horizontalArrangement = Arrangement.spacedBy(ButtonGroupDefaults.ConnectedSpaceBetween),
            ) {
                listOf(false, true).forEach { onlyAuthor ->
                    val isSelected = seeLz == onlyAuthor
                    TonalToggleButton(
                        checked = isSelected,
                        onCheckedChange = { if (it) onFilterChange(onlyAuthor) },
                        shapes = if (onlyAuthor) ButtonGroupDefaults.connectedTrailingButtonShapes()
                            else ButtonGroupDefaults.connectedLeadingButtonShapes(),
                        contentPadding = PaddingValues(horizontal = 8.dp),
                        modifier = Modifier.minimumInteractiveComponentSize()
                            .height(ButtonDefaults.ExtraSmallContainerHeight)
                            .sizeIn(minWidth = 48.dp)
                            .semantics {
                                role = Role.RadioButton
                                selected = isSelected
                            },
                    ) {
                        Text(
                            stringResource(if (onlyAuthor) R.string.title_see_lz else R.string.text_all),
                            style = MaterialTheme.typography.labelMedium,
                            maxLines = 1,
                        )
                    }
                }
            }
        }
    }
}

internal const val HIDE_THREAD_TOP_ACTION = "hideThreadTopAction"

private val threadActionSize = 48.dp
private val threadActionSpacing = 8.dp
internal fun threadActionsClearance(showReply: Boolean, showReturnToTopic: Boolean = false): Dp {
    val count = (if (showReply) 1 else 0) + (if (showReturnToTopic) 1 else 0)
    return if (count == 0) 0.dp else threadActionSize * count + threadActionSpacing * (count - 1) + 24.dp
}

internal fun threadAuthorId(firstPost: Post?, topic: ThreadInfo?, author: User?): Long? {
    val identities = listOfNotNull(firstPost?.author, topic?.author, author)
    if (identities.any { it.hidesCommentIdentity }) return null
    return sequenceOf(firstPost?.author?.id, firstPost?.author_id, topic?.author?.id, topic?.authorId, author?.id)
        .firstOrNull { it != null && it > 0L }
}

@Composable
internal fun rememberThreadActionScroll(threadId: Long): MainNavigationScrollState {
    val distance = with(LocalDensity.current) { 112.dp.toPx() }
    return remember(threadId, distance) { MainNavigationScrollState(distance) }
}

@Composable
internal fun ThreadFloatingActions(
    signedIn: Boolean,
    onClickReply: (() -> Unit)?,
    onReturnToTopic: (() -> Unit)? = null,
    scroll: MainNavigationScrollState? = null,
) {
    val visible by remember(scroll) { derivedStateOf { scroll == null || scroll.hiddenFraction < 1f } }
    if (!visible || onReturnToTopic == null && onClickReply == null) return
    Column(
        modifier = Modifier.navigationBarsPadding().graphicsLayer {
            translationY = (size.height + 32.dp.toPx()) * (scroll?.hiddenFraction ?: 0f)
        },
        horizontalAlignment = Alignment.End,
        verticalArrangement = Arrangement.spacedBy(threadActionSpacing),
    ) {
        if (onReturnToTopic != null) {
            SmallFloatingActionButton(
                onClick = {
                    scroll?.reveal()
                    onReturnToTopic()
                },
                modifier = Modifier.size(threadActionSize),
                containerColor = MaterialTheme.colorScheme.secondaryContainer,
                contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
            ) {
                Icon(
                    ImageVector.vectorResource(R.drawable.ms_vertical_align_top),
                    stringResource(R.string.thread_return_to_topic),
                    Modifier.size(20.dp),
                )
            }
        }
        if (onClickReply != null) {
            SmallFloatingActionButton(onClick = onClickReply, modifier = Modifier.size(threadActionSize)) {
                Icon(
                    ImageVector.vectorResource(R.drawable.ms_edit),
                    contentDescription = stringResource(if (signedIn) R.string.tip_reply_thread else R.string.login_to_reply),
                    modifier = Modifier.size(20.dp),
                )
            }
        }
    }
}

internal enum class DiscussionRole { Topic, Reply, ParentFloor }

@Composable
internal fun ThreadReadingMarkDialog(
    position: ThreadFloorKey,
    saveMark: suspend (Long) -> Unit,
    onDismiss: () -> Unit,
    onLeave: () -> Unit,
) {
    val scope = rememberCoroutineScope()
    var saving by remember(position) { mutableStateOf(false) }
    var error by remember(position) { mutableStateOf<String?>(null) }
    AlertDialog(
        onDismissRequest = { if (!saving) onDismiss() },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(stringResource(R.string.message_update_collect_mark, position.floor))
                error?.let { Text(stringResource(R.string.message_update_collect_mark_failed, it), color = MaterialTheme.colorScheme.error) }
            }
        },
        confirmButton = {
            TextButton(enabled = !saving, onClick = {
                if (saving) return@TextButton
                saving = true
                error = null
                scope.launch {
                    try {
                        saveMark(position.postId)
                    } catch (cancelled: CancellationException) {
                        throw cancelled
                    } catch (exception: Exception) {
                        error = exception.getErrorMessage()
                        saving = false
                        return@launch
                    }
                    onLeave()
                }
            }, shapes = ButtonDefaults.shapes()) {
                if (saving) LoadingIndicator(Modifier.size(20.dp))
                else Text(stringResource(R.string.save_reading_mark_and_return))
            }
        },
        dismissButton = {
            TextButton(enabled = !saving, onClick = onLeave, shapes = ButtonDefaults.shapes()) {
                Text(stringResource(R.string.return_without_saving_reading_mark))
            }
        },
    )
}

@Composable
internal fun TopicSurface(content: @Composable ColumnScope.() -> Unit) {
    Column(
        modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp).background(MaterialTheme.colorScheme.surfaceContainerLow),
        content = content,
    )
}

@Composable
private fun TopicHeadline(title: String) {
    Text(
        title, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.SemiBold,
        color = MaterialTheme.colorScheme.onSurface, modifier = Modifier.semantics { heading() },
    )
}

@Composable
internal fun PostCard(
    postHolder: ImmutableHolder<Post>,
    contentRenders: ImmutableList<PbContentRender>,
    subPosts: ImmutableList<SubPostItemData> = persistentListOf(),
    threadAuthorId: Long = 0L,
    blocked: Boolean = false,
    canDelete: (Post) -> Boolean = { false },
    immersiveMode: Boolean = false,
    isCollected: (Post) -> Boolean = { false },
    showSubPosts: Boolean = true,
    onUserClick: (User) -> Unit = {},
    onAgree: () -> Unit = {},
    onReplyClick: (Post) -> Unit = {},
    onSubPostReplyClick: ((Post, SubPostList) -> Unit)? = null,
    onSubPostAgree: ((SubPostList) -> Unit)? = null,
    onOpenSubPosts: (subPostId: Long) -> Unit = {},
    onMenuCopyClick: ((String) -> Unit)? = null,
    onMenuFavoriteClick: ((Post) -> Unit)? = null,
    discussionRole: DiscussionRole = DiscussionRole.Reply,
    threadTitle: String? = null,
    onMenuDeleteClick: ((Post) -> Unit)? = null,
) {
    val context = LocalContext.current
    val navigator = LocalNavigator.current
    val coroutineScope = rememberCoroutineScope()
    val post = remember(postHolder) { postHolder.get() }
    val topicTitle = if (discussionRole == DiscussionRole.Topic && post.is_ntitle != 1) {
        threadTitle?.takeIf { it.isNotBlank() } ?: post.title.takeIf { it.isNotBlank() }
    } else null
    val isContext = discussionRole != DiscussionRole.Reply
    val backdrop = if (isContext) MaterialTheme.colorScheme.surfaceContainerLow else MaterialTheme.colorScheme.surface
    val hasAgreed = remember(postHolder) {
        post.agree?.hasAgree == 1
    }
    val agreeNum = remember(postHolder) {
        post.agree?.diffAgreeNum ?: 0L
    }
    var sharing by remember(post.id) { mutableStateOf(false) }
    val menuState = rememberMenuState()
    val rules = LocalContentBlockRules.current
    val hideBlockedContent = LocalDisplayPreferences.current.hideBlockedContent || immersiveMode
    val visibleSubPosts = remember(subPosts, hideBlockedContent, rules) {
        if (!hideBlockedContent && rules.isEmpty) return@remember subPosts
        subPosts.mapNotNull { item ->
            val blockedReply = item.blocked || rules.blocksNestedReply(item.subPost.get { author }) {
                item.subPostContent.visibleReplyBody()
            }
            when {
                blockedReply && hideBlockedContent -> null
                blockedReply != item.blocked -> item.copy(blocked = true)
                else -> item
            }
        }
    }
    val moreReplies = post.sub_post_number > subPosts.size
    BlockableContent(
        blocked = blocked,
        blockedTip = {
            BlockTip {
                Text(
                    text = stringResource(id = R.string.tip_blocked_post, postHolder.get { floor }),
                )
            }
        },
        hideBlockedContent = hideBlockedContent,
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 8.dp, horizontal = 16.dp)
    ) {
        CommentLongClickMenu(
            menuState = menuState,
            phraseSource = if (discussionRole == DiscussionRole.Topic || post.floor == 1) null else {
                { contentRenders.joinToString("") }
            },
            indication = null,
            onClick = {
                onReplyClick(post)
            }.takeIf { !context.appPreferences.hideReply },
            onDoubleClick = if (LocalDisplayPreferences.current.doubleTapLike &&
                discussionRole == DiscussionRole.Reply && post.floor > 1 && post.id > 0) {
                { if (!hasAgreed) onAgree() }
            } else null,
            menuContent = {
                if (!context.appPreferences.hideReply) {
                    DropdownMenuItem(
                        text = { Text(text = stringResource(id = R.string.btn_reply)) },
                        onClick = {
                            onReplyClick(post)
                            menuState.expanded = false
                        }
                    )
                }
                if (onMenuCopyClick != null) {
                    DropdownMenuItem(
                        text = { Text("分享长图") },
                        onClick = {
                            menuState.expanded = false
                            sharing = true
                        }
                    )
                    DropdownMenuItem(
                        text = { Text(text = stringResource(id = R.string.menu_copy)) },
                        onClick = {
                            onMenuCopyClick(post.content.plainText)
                            menuState.expanded = false
                        }
                    )
                }
                DropdownMenuItem(
                    text = { Text(text = stringResource(id = R.string.title_report)) },
                    onClick = {
                        coroutineScope.launch {
                            TiebaUtil.reportPost(context, navigator, post.id.toString())
                        }
                        menuState.expanded = false
                    }
                )
                if (onMenuFavoriteClick != null) {
                    DropdownMenuItem(
                        text = {
                            Text(stringResource(if (isCollected(post)) R.string.title_collect_on else R.string.title_collect_floor))
                        },
                        onClick = {
                            onMenuFavoriteClick(post)
                            menuState.expanded = false
                        }
                    )
                }
                if (canDelete(post) && onMenuDeleteClick != null) {
                    DropdownMenuItem(
                        text = { Text(text = stringResource(id = R.string.title_delete)) },
                        onClick = {
                            onMenuDeleteClick(post)
                            menuState.expanded = false
                        }
                    )
                }
            }
        ) {
            Column(Modifier.fillMaxWidth().background(backdrop)) {
                CommentLayout(
                    modifier = Modifier.fillMaxWidth().captureComment(sharing, backdrop) { sharing = false }
                        .padding(horizontal = 16.dp, vertical = if (isContext) 16.dp else 12.dp),
                    background = backdrop,
                    header = {
                        if (topicTitle != null) TopicHeadline(topicTitle)
                        if (!immersiveMode) {
                            CommentHeader(
                                author = post.author,
                                threadAuthorId = threadAuthorId,
                                time = post.time.toLong(),
                                floor = post.floor,
                                nameStyle = MaterialTheme.typography.titleMedium,
                                authorHeading = topicTitle == null,
                                onUserClick = onUserClick,
                                action = if (post.floor > 1 && post.id > 0) {
                                    { PostAgreeBtn(hasAgreed = hasAgreed, agreeNum = agreeNum, onClick = onAgree) }
                                } else null,
                            )
                        }
                    },
                    content = {
                        if (isCollected(post)) {
                            Chip(
                                text = stringResource(id = R.string.title_collected_floor),
                                invertColor = true,
                                prefixIcon = {
                                    Icon(
                                        imageVector = ImageVector.vectorResource(R.drawable.ms_star_filled),
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            )
                        }

                        contentRenders.fastForEach { it.Render() }
                    }
                )
                if (showSubPosts && !immersiveMode && (visibleSubPosts.isNotEmpty() || moreReplies)) {
                    Column(Modifier.padding(start = 16.dp, end = 16.dp, bottom = 12.dp)) {
                        ReplyPreviewGroup {
                            visibleSubPosts.forEachIndexed { index, item ->
                                if (index > 0) CommentDivider(horizontalInset = 12.dp)
                                BlockableContent(
                                    blocked = item.blocked,
                                    blockedTip = {
                                        Text(
                                            text = stringResource(R.string.tip_blocked_sub_post),
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                        )
                                    },
                                ) {
                                    SubPostItem(
                                        subPostList = item.subPost,
                                        subPostContent = item.subPostContent,
                                        renders = item.renders,
                                        threadAuthorId = threadAuthorId,
                                        onUserClick = onUserClick,
                                        onAgree = onSubPostAgree,
                                        onReplyClick = onSubPostReplyClick?.let { reply -> { reply(post, it) } },
                                        onOpenSubPosts = onOpenSubPosts,
                                        onMenuCopyClick = onMenuCopyClick?.let { copy -> { copy(it.content.plainText) } },
                                    )
                                }
                            }
                            if (moreReplies) {
                                TextButton(
                                    onClick = { onOpenSubPosts(0) },
                                    shapes = ButtonDefaults.shapes(),
                                    modifier = Modifier.padding(start = 4.dp),
                                ) {
                                    Text(stringResource(R.string.open_all_sub_posts, post.sub_post_number))
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ReplyPreviewGroup(content: @Composable ColumnScope.() -> Unit) {
    val background = MaterialTheme.colorScheme.surfaceContainer
    Surface(modifier = Modifier.fillMaxWidth().padding(start = 8.dp),
        shape = MaterialTheme.shapes.medium, color = background) {
        ProvideCommentLinkColor(background) { Column(content = content) }
    }
}

@Composable
internal fun SubPostItem(
    subPostList: ImmutableHolder<SubPostList>,
    subPostContent: AnnotatedString,
    renders: ImmutableList<PbContentRender>,
    threadAuthorId: Long,
    onUserClick: (User) -> Unit,
    onReplyClick: ((SubPostList) -> Unit)?,
    onOpenSubPosts: (Long) -> Unit,
    onMenuCopyClick: ((SubPostList) -> Unit)?,
    onAgree: ((SubPostList) -> Unit)? = null,
) {
    val context = LocalContext.current
    val navigator = LocalNavigator.current
    val coroutineScope = rememberCoroutineScope()
    var sharing by remember(subPostList) { mutableStateOf(false) }
    val menuState = rememberMenuState()
    CommentLongClickMenu(
        menuState = menuState,
        phraseSource = { subPostContent.visibleReplyBody() },
        menuContent = {
            if (!context.appPreferences.hideReply && onReplyClick != null) {
                DropdownMenuItem(
                    text = { Text(text = stringResource(id = R.string.title_reply)) },
                    onClick = {
                        onReplyClick(subPostList.get())
                        menuState.expanded = false
                    }
                )
            }
            DropdownMenuItem(
                text = { Text("分享长图") },
                onClick = {
                    menuState.expanded = false
                    sharing = true
                }
            )
            if (onMenuCopyClick != null) {
                DropdownMenuItem(
                    text = { Text(text = stringResource(id = R.string.menu_copy)) },
                    onClick = {
                        onMenuCopyClick(subPostList.get())
                        menuState.expanded = false
                    }
                )
            }
            DropdownMenuItem(
                text = { Text(text = stringResource(id = R.string.title_report)) },
                onClick = {
                    coroutineScope.launch {
                        TiebaUtil.reportPost(context, navigator, subPostList.get { id }.toString())
                    }
                    menuState.expanded = false
                }
            )
        },
        onClick = {
            onOpenSubPosts(subPostList.get { id })
        }
    ) {
        val author = subPostList.get { author }
        val firstText = (renders.firstOrNull() as? TextContentRender)?.text ?: subPostContent
        val directed = remember(firstText) { firstText.splitDirectedReply() }
        val reply = subPostList.get()
        val agree = reply.agree
        Column(
            modifier = Modifier.fillMaxWidth()
                .captureComment(sharing, MaterialTheme.colorScheme.surfaceContainer) { sharing = false }
                .padding(horizontal = 12.dp, vertical = 6.dp),
            verticalArrangement = Arrangement.spacedBy(3.dp),
        ) {
            CommentHeader(
                author = author, threadAuthorId = threadAuthorId, onUserClick = onUserClick,
                compact = true, time = null, showMetadata = false,
                recipient = directed?.let { { ReplyRecipient(it) } },
                action = if (reply.id > 0 && agree != null && onAgree != null) {
                    { PostAgreeBtn(agree.hasAgree == 1, agree.diffAgreeNum, onClick = { onAgree(reply) }) }
                } else null,
            )
            if (renders.any { it is PicContentRender }) {
                renders.forEachIndexed { index, render ->
                    if (render is PicContentRender) render.NestedPicture(compact = true)
                    else {
                        val text = if (index == 0 && directed != null) directed.body
                            else if (render is TextContentRender) render.text else AnnotatedString(render.toString())
                        PreviewReplyText(text, sharing)
                    }
                }
            } else PreviewReplyText(directed?.body ?: subPostContent, sharing)
            CommentMetadata(time = reply.time.toLong(), ipAddress = author?.ip_address)
        }
    }
}

@Composable
private fun PreviewReplyText(body: AnnotatedString, sharing: Boolean) {
    if (body.isNotEmpty()) PbContentText(
        text = body, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurface,
        overflow = TextOverflow.Ellipsis, maxLines = if (sharing) Int.MAX_VALUE else 4,
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun ThreadMenuDragHandle() {
    BoxWithConstraints(Modifier.fillMaxWidth().padding(horizontal = 16.dp), contentAlignment = Alignment.Center) {
        BottomSheetDefaults.DragHandle(width = maxWidth * .25f, color = MaterialTheme.colorScheme.primary)
    }
}

@Composable
internal fun ThreadMenu(
    hasAgreed: Boolean,
    agreeNum: Long,
    isCollected: Boolean,
    isImmersiveMode: Boolean,
    isDesc: Boolean,
    canDelete: () -> Boolean,
    onAgree: () -> Unit,
    onCollectClick: () -> Unit,
    onImmersiveModeClick: () -> Unit,
    onDescClick: () -> Unit,
    onJumpPageClick: () -> Unit,
    onShareClick: () -> Unit,
    onCopyLinkClick: () -> Unit,
    onReportClick: () -> Unit,
    onDeleteClick: () -> Unit,
    modifier: Modifier = Modifier,
    onFindClick: (() -> Unit)? = null,
    onPrivacy: ((Boolean) -> Unit)? = null,
    onSaveOfflineClick: (() -> Unit)? = null,
) {
    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        VerticalGrid(
            column = 2,
            verticalArrangement = Arrangement.spacedBy(16.dp),
            horizontalArrangement = Arrangement.spacedBy(16.dp),
            rowModifier = Modifier.height(IntrinsicSize.Min),
            modifier = Modifier.padding(horizontal = 16.dp),
        ) {
            item {
                ThreadMenuToggle(
                    text = {
                        TextWithMinWidth(
                            text = stringResource(if (hasAgreed) R.string.thread_liked else R.string.title_agree) +
                                if (agreeNum > 0) " ${agreeNum.getShortNumString()}" else "",
                            minLength = 4
                        )
                    },
                    checked = hasAgreed,
                    onClick = onAgree,
                    icon = {
                        Icon(
                            imageVector = ImageVector.vectorResource(if (hasAgreed) R.drawable.ms_favorite_filled else R.drawable.ms_favorite),
                            contentDescription = null
                        )
                    },
                    modifier = Modifier.fillMaxSize()
                )
            }
            item {
                ThreadMenuToggle(
                    text = {
                        TextWithMinWidth(
                            text = stringResource(
                                id = if (isCollected) R.string.title_collected else R.string.title_uncollected
                            ),
                            minLength = 4
                        )
                    },
                    checked = isCollected,
                    onClick = onCollectClick,
                    icon = {
                        Icon(
                            imageVector = ImageVector.vectorResource(if (isCollected) R.drawable.ms_star_filled else R.drawable.ms_star),
                            contentDescription = null
                        )
                    },
                    modifier = Modifier.fillMaxSize()
                )
            }
            item {
                ThreadMenuToggle(
                    text = {
                        TextWithMinWidth(
                            text = stringResource(
                                id = R.string.title_pure_read
                            ),
                            minLength = 4
                        )
                    },
                    checked = isImmersiveMode,
                    onClick = onImmersiveModeClick,
                    icon = {
                        Icon(
                            imageVector = ImageVector.vectorResource(if (isImmersiveMode) R.drawable.ms_chrome_reader_mode_filled else R.drawable.ms_chrome_reader_mode),
                            contentDescription = null
                        )
                    },
                    modifier = Modifier.fillMaxSize()
                )
            }
            item {
                ThreadMenuToggle(
                    text = {
                        TextWithMinWidth(
                            text = stringResource(
                                id = R.string.title_sort
                            ),
                            minLength = 4
                        )
                    },
                    checked = isDesc,
                    onClick = onDescClick,
                    icon = {
                        Icon(
                            imageVector = ImageVector.vectorResource(R.drawable.ms_sort),
                            contentDescription = null
                        )
                    },
                    modifier = Modifier.fillMaxSize()
                )
            }
        }
        Column {
            if (onFindClick != null) ListMenuItem(
                icon = ImageVector.vectorResource(R.drawable.ms_search),
                text = stringResource(R.string.thread_find),
                iconColor = MaterialTheme.colorScheme.onSurface,
                onClick = onFindClick,
                modifier = Modifier.fillMaxWidth(),
            )
            if (onPrivacy != null) {
                for (hide in listOf(true, false)) ListMenuItem(
                    icon = ImageVector.vectorResource(if (hide) R.drawable.ms_visibility_off else R.drawable.ms_person),
                    text = if (hide) "从个人主页隐藏" else "在个人主页公开",
                    iconColor = MaterialTheme.colorScheme.onSurface,
                    onClick = { onPrivacy(hide) },
                    modifier = Modifier.fillMaxWidth(),
                )
            }
            if (onSaveOfflineClick != null) ListMenuItem(
                icon = ImageVector.vectorResource(R.drawable.ms_bookmark),
                text = stringResource(R.string.offline_save),
                iconColor = MaterialTheme.colorScheme.onSurface,
                onClick = onSaveOfflineClick,
                modifier = Modifier.fillMaxWidth(),
            )
            ListMenuItem(
                icon = ImageVector.vectorResource(R.drawable.ms_rocket_launch),
                text = stringResource(id = R.string.title_jump_page),
                iconColor = MaterialTheme.colorScheme.onSurface,
                onClick = onJumpPageClick,
                modifier = Modifier.fillMaxWidth(),
            )
            ListMenuItem(
                icon = ImageVector.vectorResource(R.drawable.ms_share),
                text = stringResource(id = R.string.title_share),
                iconColor = MaterialTheme.colorScheme.onSurface,
                onClick = onShareClick,
                modifier = Modifier.fillMaxWidth(),
            )
            ListMenuItem(
                icon = ImageVector.vectorResource(R.drawable.ms_content_copy),
                text = stringResource(id = R.string.title_copy_link),
                iconColor = MaterialTheme.colorScheme.onSurface,
                onClick = onCopyLinkClick,
                modifier = Modifier.fillMaxWidth(),
            )
            ListMenuItem(
                icon = ImageVector.vectorResource(R.drawable.ms_report),
                text = stringResource(id = R.string.title_report),
                iconColor = MaterialTheme.colorScheme.onSurface,
                onClick = onReportClick,
                modifier = Modifier.fillMaxWidth(),
            )
            if (canDelete()) {
                ListMenuItem(
                    icon = ImageVector.vectorResource(R.drawable.ms_delete),
                    text = stringResource(id = R.string.title_delete),
                    iconColor = MaterialTheme.colorScheme.onSurface,
                    onClick = onDeleteClick,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
    }
}

private fun List<PbContentRender>.toOfflineBody(): List<OfflineBody> = mapNotNull { render ->
    when (render) {
        is TextContentRender -> OfflineBody(text = render.text.text)
        is PicContentRender -> OfflineBody(image = render.picUrl.ifBlank { render.originUrl })
        else -> null
    }
}
