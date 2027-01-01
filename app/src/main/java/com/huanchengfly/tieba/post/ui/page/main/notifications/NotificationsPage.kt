@file:OptIn(androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class)

package com.huanchengfly.tieba.post.ui.page.main.notifications

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import kotlinx.coroutines.launch
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.res.vectorResource
import com.huanchengfly.tieba.post.R
import com.huanchengfly.tieba.post.ui.page.LocalNavigator
import com.huanchengfly.tieba.post.ui.page.ProvideNavigator
import com.huanchengfly.tieba.post.ui.page.destinations.LoginPageDestination
import com.huanchengfly.tieba.post.ui.page.destinations.SearchPageDestination
import com.huanchengfly.tieba.post.ui.page.main.notifications.list.NotificationsListPage
import com.huanchengfly.tieba.post.ui.page.thread.tabs.ThreadTabsButton
import com.huanchengfly.tieba.post.ui.page.main.notifications.list.NotificationsType
import com.huanchengfly.tieba.post.ui.widgets.compose.ActionItem
import com.huanchengfly.tieba.post.ui.widgets.compose.BackNavigationIcon
import com.huanchengfly.tieba.post.ui.widgets.compose.LazyLoadHorizontalPager
import com.huanchengfly.tieba.post.ui.widgets.compose.MyScaffold
import com.huanchengfly.tieba.post.ui.widgets.compose.StateIllustration
import com.huanchengfly.tieba.post.ui.widgets.compose.TipScreen
import com.huanchengfly.tieba.post.ui.widgets.compose.TitleCentredToolbar
import com.huanchengfly.tieba.post.ui.widgets.compose.Toolbar
import com.huanchengfly.tieba.post.ui.widgets.compose.accountNavIconIfCompact
import com.huanchengfly.tieba.post.utils.AccountUtil.LocalAccount
import com.ramcosta.composedestinations.annotation.DeepLink
import com.ramcosta.composedestinations.annotation.Destination
import com.ramcosta.composedestinations.navigation.DestinationsNavigator

@Destination(deepLinks = [DeepLink(uriPattern = "tblite://notifications/{initialTab}")])
@Composable
fun NotificationsPage(navigator: DestinationsNavigator, initialTab: Int = 0) {
    ProvideNavigator(navigator) {
        NotificationInbox(initialTab, standalone = true)
    }
}

@Composable
fun NotificationsPage(initialTab: Int = 0) {
    NotificationInbox(initialTab, standalone = false)
}

@Composable
private fun NotificationInbox(initialTab: Int, standalone: Boolean) {
    val navigator = LocalNavigator.current
    val accountId = LocalAccount.current?.uid
    val types = NotificationsType.entries
    val likesIndex = types.size + if (standalone) 0 else 1
    val tabsCount = likesIndex + 1
    val pager = rememberPagerState(initialPage = initialTab.coerceIn(0, tabsCount - 1)) { tabsCount }
    fun noticeAt(index: Int): NotificationsType? = types.getOrNull(index - if (standalone) 0 else 1)
    val scope = rememberCoroutineScope()
    val tabs: @Composable ColumnScope.() -> Unit = {
        PrimaryTabRow(selectedTabIndex = pager.currentPage, divider = {}, containerColor = Color.Transparent) {
            repeat(tabsCount) { index ->
                Tab(
                    selected = pager.currentPage == index,
                    onClick = { scope.launch { pager.animateScrollToPage(index) } },
                    text = {
                        Text(stringResource(if (index == likesIndex) R.string.received_likes else when (noticeAt(index)) {
                            NotificationsType.ReplyMe -> R.string.title_reply_me
                            NotificationsType.AtMe -> R.string.title_at_me
                            null -> R.string.title_chat_channels
                        }), maxLines = 1, softWrap = false,
                            style = androidx.compose.material3.MaterialTheme.typography.labelLarge,
                            overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
                    },
                )
            }
        }
    }
    MyScaffold(
        modifier = Modifier.fillMaxSize(),
        backgroundColor = Color.Transparent,
        topBar = {
            if (standalone) {
                TitleCentredToolbar(
                    title = stringResource(R.string.title_notifications),
                    navigationIcon = { BackNavigationIcon { navigator.navigateUp() } },
                    content = tabs,
                )
            } else {
                Toolbar(
                    title = stringResource(R.string.title_notifications),
                    navigationIcon = accountNavIconIfCompact(),
                    actions = {
                        ActionItem(icon = ImageVector.vectorResource(R.drawable.ms_search), contentDescription = stringResource(R.string.title_search)) {
                            navigator.navigate(SearchPageDestination)
                        }
                        ThreadTabsButton(navigator)
                    },
                    content = tabs,
                )
            }
        },
    ) { padding ->
        if (accountId == null) {
            Box(Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.Center) {
                TipScreen(
                    title = { Text(stringResource(R.string.notification_guest_title)) },
                    image = { StateIllustration(ImageVector.vectorResource(R.drawable.ms_notifications)) },
                    message = { Text(stringResource(R.string.notification_guest_summary)) },
                    actions = {
                        Button(onClick = { navigator.navigate(LoginPageDestination) }, shapes = ButtonDefaults.shapes()) {
                            Text(stringResource(R.string.button_login))
                        }
                    },
                )
            }
        } else {
            LazyLoadHorizontalPager(
                state = pager,
                contentPadding = padding,
                verticalAlignment = Alignment.Top,
                key = { if (it == likesIndex) "likes" else noticeAt(it)?.name ?: "channels" },
                modifier = Modifier.fillMaxSize(),
            ) { page ->
                val notice = noticeAt(page)
                when {
                    page == likesIndex -> ReceivedLikesPage(accountId)
                    notice == null -> ForumChannelsPage(accountId)
                    else -> NotificationsListPage(notice, accountId)
                }
            }
        }
    }
}
