package com.huanchengfly.tieba.post.ui.page.settings

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.res.vectorResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.huanchengfly.tieba.post.R
import com.huanchengfly.tieba.post.dataStore
import com.huanchengfly.tieba.post.models.database.Account
import com.huanchengfly.tieba.post.ui.common.prefs.GroupHeader
import com.huanchengfly.tieba.post.ui.common.prefs.PrefsScreen
import com.huanchengfly.tieba.post.ui.common.prefs.widgets.TextPref
import com.huanchengfly.tieba.post.ui.page.LocalNavigator
import com.huanchengfly.tieba.post.ui.page.ProvideNavigator
import com.huanchengfly.tieba.post.ui.page.destinations.CloudForumSettingsPageDestination
import com.huanchengfly.tieba.post.ui.page.destinations.CrashReportsPageDestination
import com.huanchengfly.tieba.post.ui.page.destinations.LocalBackupPageDestination
import com.huanchengfly.tieba.post.ui.page.destinations.AccountManagePageDestination
import com.huanchengfly.tieba.post.ui.page.destinations.BlockSettingsPageDestination
import com.huanchengfly.tieba.post.ui.page.destinations.CustomSettingsPageDestination
import com.huanchengfly.tieba.post.ui.page.destinations.HabitSettingsPageDestination
import com.huanchengfly.tieba.post.ui.page.destinations.LoginPageDestination
import com.huanchengfly.tieba.post.ui.page.destinations.MoreSettingsPageDestination
import com.huanchengfly.tieba.post.ui.page.destinations.OKSignSettingsPageDestination
import com.huanchengfly.tieba.post.ui.widgets.compose.Avatar
import com.huanchengfly.tieba.post.ui.widgets.compose.AvatarIcon
import com.huanchengfly.tieba.post.ui.widgets.compose.BackNavigationIcon
import com.huanchengfly.tieba.post.ui.widgets.compose.MyScaffold
import com.huanchengfly.tieba.post.ui.widgets.compose.Sizes
import com.huanchengfly.tieba.post.ui.widgets.compose.TitleCentredToolbar
import com.huanchengfly.tieba.post.utils.AccountUtil.LocalAccount
import com.huanchengfly.tieba.post.utils.StringUtil
import com.ramcosta.composedestinations.annotation.Destination
import com.ramcosta.composedestinations.navigation.DestinationsNavigator

/** Shared spacing for all preference icons; no spacer after the icon. */
@Composable
internal fun LeadingIcon(content: @Composable () -> Unit) {
    Box(
        modifier = Modifier.width(48.dp),
        contentAlignment = Alignment.CenterStart,
    ) {
        CompositionLocalProvider(
            LocalContentColor provides MaterialTheme.colorScheme.primary,
            content = content,
        )
    }
}

@Composable
fun NowAccountItem(account: Account?, modifier: Modifier = Modifier) {
    val navigator = LocalNavigator.current
    if (account != null) {
        TextPref(
            title = stringResource(id = R.string.title_account_manage),
            summary = stringResource(
                id = R.string.summary_now_account,
                account.nameShow ?: account.name
            ),
            onClick = { navigator.navigate(AccountManagePageDestination) },
            leadingIcon = {
                LeadingIcon {
                    Avatar(
                        data = StringUtil.getAvatarUrl(account.portrait),
                        size = Sizes.Small,
                        contentDescription = null,
                    )
                }
            },
            modifier = modifier,
        )
    } else {
        TextPref(
            title = stringResource(id = R.string.title_account_manage),
            summary = stringResource(id = R.string.summary_not_logged_in),
            onClick = { navigator.navigate(LoginPageDestination) },
            leadingIcon = {
                LeadingIcon {
                    AvatarIcon(
                        icon = ImageVector.vectorResource(R.drawable.ms_account_circle),
                        size = Sizes.Small,
                        contentDescription = stringResource(id = R.string.title_new_account),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        backgroundColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                    )
                }
            },
            modifier = modifier,
        )
    }
}

@Destination
@Composable
fun SettingsPage(navigator: DestinationsNavigator) {
    val search = androidx.compose.runtime.saveable.rememberSaveable { androidx.compose.runtime.mutableStateOf(false) }
    if (search.value) {
        SettingsSearch(navigator) { search.value = false }
        return
    }
    ProvideNavigator(navigator = navigator) {
        MyScaffold(
            backgroundColor = MaterialTheme.colorScheme.surface,
            topBar = {
                TitleCentredToolbar(
                    title = {
                        Text(
                            text = stringResource(id = R.string.title_settings),
                            fontWeight = FontWeight.Bold,
                            style = MaterialTheme.typography.titleLarge,
                        )
                    },
                    actions = {
                        androidx.compose.material3.IconButton(onClick = { search.value = true }) {
                            androidx.compose.material3.Icon(ImageVector.vectorResource(R.drawable.ms_search), "搜索设置")
                        }
                    },
                    navigationIcon = {
                        BackNavigationIcon(onBackPressed = { navigator.navigateUp() })
                    },
                )
            },
        ) { padding ->
            PrefsScreen(
                dataStore = LocalContext.current.dataStore,
                dividerThickness = 0.dp,
                modifier = Modifier.padding(padding).fillMaxSize(),
            ) {
                prefsGroup(header = { GroupHeader(stringResource(R.string.settings_section_account)) }) {
                    prefsItem {
                        NowAccountItem(account = LocalAccount.current)
                    }
                    prefsItem {
                        TextPref(
                            title = stringResource(R.string.title_block_settings),
                            summary = stringResource(R.string.summary_block_settings),
                            leadingIcon = {
                                LeadingIcon {
                                    AvatarIcon(
                                        icon = ImageVector.vectorResource(R.drawable.ms_block),
                                        size = Sizes.Small,
                                        contentDescription = null,
                                    )
                                }
                            },
                            darkenOnDisable = false,
                            onClick = { navigator.navigate(BlockSettingsPageDestination) },
                        )
                    }
                    prefsItem {
                        TextPref(
                            title = stringResource(R.string.cloud_forums),
                            leadingIcon = { LeadingIcon { AvatarIcon(ImageVector.vectorResource(R.drawable.ms_cloud_off), Sizes.Small, null) } },
                            darkenOnDisable = false,
                            onClick = { navigator.navigate(CloudForumSettingsPageDestination) },
                        )
                    }
                }

                prefsGroup(header = { GroupHeader(stringResource(R.string.settings_section_appearance)) }) {
                    prefsItem {
                        TextPref(
                            title = stringResource(R.string.title_settings_custom),
                            summary = stringResource(R.string.summary_settings_custom),
                            leadingIcon = {
                                LeadingIcon {
                                    AvatarIcon(
                                        icon = ImageVector.vectorResource(R.drawable.ms_brush),
                                        size = Sizes.Small,
                                        contentDescription = null,
                                    )
                                }
                            },
                            darkenOnDisable = false,
                            onClick = { navigator.navigate(CustomSettingsPageDestination()) },
                        )
                    }
                    prefsItem {
                        TextPref(
                            title = stringResource(R.string.title_settings_read_habit),
                            summary = stringResource(R.string.summary_settings_habit),
                            leadingIcon = {
                                LeadingIcon {
                                    AvatarIcon(
                                        icon = ImageVector.vectorResource(R.drawable.ms_dashboard_customize),
                                        size = Sizes.Small,
                                        contentDescription = null,
                                    )
                                }
                            },
                            darkenOnDisable = false,
                            onClick = { navigator.navigate(HabitSettingsPageDestination()) },
                        )
                    }
                }

                prefsGroup(header = { GroupHeader(stringResource(R.string.settings_section_tools)) }) {
                    prefsItem {
                        TextPref(
                            title = stringResource(R.string.backup_title),
                            leadingIcon = {
                                LeadingIcon {
                                    AvatarIcon(
                                        icon = ImageVector.vectorResource(R.drawable.ms_save),
                                        size = Sizes.Small,
                                        contentDescription = null,
                                    )
                                }
                            },
                            darkenOnDisable = false,
                            onClick = { navigator.navigate(LocalBackupPageDestination) },
                        )
                    }
                    prefsItem {
                        TextPref(
                            title = stringResource(R.string.title_oksign),
                            summary = stringResource(R.string.summary_settings_oksign),
                            leadingIcon = {
                                LeadingIcon {
                                    AvatarIcon(
                                        icon = ImageVector.vectorResource(R.drawable.ms_rocket_launch),
                                        size = Sizes.Small,
                                        contentDescription = null,
                                    )
                                }
                            },
                            darkenOnDisable = false,
                            onClick = { navigator.navigate(OKSignSettingsPageDestination()) },
                        )
                    }
                    prefsItem {
                        TextPref(
                            title = stringResource(R.string.title_settings_more),
                            summary = stringResource(R.string.summary_settings_more),
                            leadingIcon = {
                                LeadingIcon {
                                    AvatarIcon(
                                        icon = ImageVector.vectorResource(R.drawable.ms_more_horiz),
                                        size = Sizes.Small,
                                        contentDescription = null,
                                    )
                                }
                            },
                            darkenOnDisable = false,
                            onClick = { navigator.navigate(MoreSettingsPageDestination()) },
                        )
                    }
                    prefsItem {
                        TextPref(
                            title = stringResource(R.string.crash_reports),
                            leadingIcon = { LeadingIcon { AvatarIcon(ImageVector.vectorResource(R.drawable.ms_bug_report), Sizes.Small, null) } },
                            darkenOnDisable = false,
                            onClick = { navigator.navigate(CrashReportsPageDestination) },
                        )
                    }
                }
            }
        }
    }
}
