package com.huanchengfly.tieba.post.ui.page.settings.habit

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.res.vectorResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.huanchengfly.tieba.post.R
import com.huanchengfly.tieba.post.dataStore
import com.huanchengfly.tieba.post.ui.common.prefs.PrefsScreen
import com.huanchengfly.tieba.post.ui.common.prefs.widgets.ListPref
import com.huanchengfly.tieba.post.ui.common.prefs.widgets.SwitchPref
import com.huanchengfly.tieba.post.ui.page.settings.LeadingIcon
import com.huanchengfly.tieba.post.ui.page.thread.HIDE_THREAD_TOP_ACTION
import com.huanchengfly.tieba.post.ui.widgets.compose.AvatarIcon
import com.huanchengfly.tieba.post.ui.widgets.compose.BackNavigationIcon
import com.huanchengfly.tieba.post.ui.widgets.compose.MyScaffold
import com.huanchengfly.tieba.post.ui.widgets.compose.Sizes
import com.huanchengfly.tieba.post.ui.widgets.compose.TitleCentredToolbar
import com.huanchengfly.tieba.post.utils.RecordBrowsingHistoryKey
import com.huanchengfly.tieba.post.utils.isPhotoPickerAvailable
import com.ramcosta.composedestinations.annotation.Destination
import com.ramcosta.composedestinations.navigation.DestinationsNavigator

@OptIn(ExperimentalComposeUiApi::class)
@Destination
@Composable
fun HabitSettingsPage(
    navigator: DestinationsNavigator,
    highlight: Int = -1,
) {
    val context = LocalContext.current
    MyScaffold(
        backgroundColor = Color.Transparent,
        topBar = {
            TitleCentredToolbar(
                title = {
                    Text(
                        text = stringResource(id = R.string.title_settings_read_habit),
                        fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleLarge
                    )
                },
                navigationIcon = {
                    BackNavigationIcon(onBackPressed = { navigator.navigateUp() })
                }
            )
        },
    ) { paddingValues ->
        PrefsScreen(
            highlight = highlight,
            dataStore = LocalContext.current.dataStore,
            dividerThickness = 0.dp,
            modifier = Modifier
                .padding(paddingValues)
                .fillMaxSize(),
        ) {
            prefsItem {
                ListPref(
                    key = "image_load_type",
                    title = stringResource(id = R.string.title_settings_image_load_type),
                    entries = mapOf(
                        "0" to stringResource(id = R.string.title_image_load_type_smart_origin),
                        "1" to stringResource(id = R.string.title_image_load_type_smart_load),
                        "2" to stringResource(id = R.string.title_image_load_type_all_origin),
                        "3" to stringResource(id = R.string.title_image_load_type_all_no)
                    ),
                    useSelectedAsSummary = true,
                    defaultValue = "0",
                    leadingIcon = {
                        LeadingIcon {
                            AvatarIcon(
                                icon = ImageVector.vectorResource(R.drawable.ms_image),
                                size = Sizes.Small,
                                contentDescription = null,
                            )
                        }
                    },
                )
            }
            prefsItem {
                ListPref(
                    key = "pic_watermark_type",
                    title = stringResource(id = R.string.title_settings_image_watermark),
                    entries = mapOf(
                        "0" to stringResource(id = R.string.title_image_watermark_none),
                        "1" to stringResource(id = R.string.title_image_watermark_user_name),
                        "2" to stringResource(id = R.string.title_image_watermark_forum_name)
                    ),
                    useSelectedAsSummary = true,
                    defaultValue = "2",
                    leadingIcon = {
                        LeadingIcon {
                            AvatarIcon(
                                icon = ImageVector.vectorResource(R.drawable.ms_branding_watermark),
                                size = Sizes.Small,
                                contentDescription = null,
                            )
                        }
                    },
                )
            }
            prefsItem {
                SwitchPref(
                    key = HIDE_THREAD_TOP_ACTION,
                    title = stringResource(R.string.hide_thread_top_action),
                    summary = stringResource(R.string.hide_thread_top_action_summary),
                    leadingIcon = {
                        LeadingIcon {
                            AvatarIcon(
                                icon = ImageVector.vectorResource(R.drawable.ms_vertical_align_top),
                                size = Sizes.Small,
                                contentDescription = null,
                            )
                        }
                    },
                )
            }
            prefsItem {
                SwitchPref(
                    key = "imageDarkenWhenNightMode",
                    title = stringResource(id = R.string.settings_image_darken_when_night_mode),
                    defaultChecked = true,
                ) {
                    LeadingIcon {
                        AvatarIcon(
                            icon = ImageVector.vectorResource(R.drawable.ms_nights_stay),
                            size = Sizes.Small,
                            contentDescription = null,
                        )
                    }
                }
            }
            prefsItem {
                ListPref(
                    key = "default_sort_type",
                    title = stringResource(id = R.string.title_settings_default_sort_type),
                    entries = mapOf(
                        "0" to stringResource(id = R.string.title_sort_by_reply),
                        "1" to stringResource(id = R.string.title_sort_by_send),
                        "2" to stringResource(R.string.forum_sort_follow),
                        "3" to stringResource(R.string.forum_sort_hot),
                    ),
                    useSelectedAsSummary = true,
                    defaultValue = "0",
                    leadingIcon = {
                        LeadingIcon {
                            AvatarIcon(
                                icon = ImageVector.vectorResource(R.drawable.ms_calendar_view_day),
                                size = Sizes.Small,
                                contentDescription = null,
                            )
                        }
                    },
                )
            }
            prefsItem {
                ListPref(
                    key = "forumFabFunction",
                    title = stringResource(id = R.string.settings_forum_fab_function),
                    defaultValue = "post",
                    leadingIcon = {
                        LeadingIcon {
                            AvatarIcon(
                                icon = ImageVector.vectorResource(R.drawable.ms_exit_to_app),
                                size = Sizes.Small,
                                contentDescription = null,
                            )
                        }
                    },
                    useSelectedAsSummary = true,
                    entries = mapOf(
                        "post" to stringResource(id = R.string.btn_post),
                        "refresh" to stringResource(id = R.string.btn_refresh),
                        "back_to_top" to stringResource(id = R.string.btn_back_to_top),
                        "hide" to stringResource(id = R.string.btn_hide)
                    )
                )
            }
            prefsItem {
                SwitchPref(
                    key = "hideMedia",
                    title = stringResource(id = R.string.title_hide_media),
                    defaultChecked = false
                ) {
                    LeadingIcon {
                        AvatarIcon(
                            icon = ImageVector.vectorResource(R.drawable.ms_collapse_all),
                            size = Sizes.Small,
                            contentDescription = null,
                        )
                    }
                }
            }
            prefsItem {
                SwitchPref(
                    key = "collect_thread_see_lz",
                    title = stringResource(id = R.string.settings_collect_thread_see_lz),
                    defaultChecked = true,
                    leadingIcon = {
                        LeadingIcon {
                            AvatarIcon(
                                icon = ImageVector.vectorResource(R.drawable.ms_star),
                                size = Sizes.Small,
                                contentDescription = null,
                            )
                        }
                    },
                    summaryOn = stringResource(id = R.string.tip_collect_thread_see_lz_on),
                    summaryOff = stringResource(id = R.string.tip_collect_thread_see_lz)
                )
            }
            prefsItem {
                SwitchPref(
                    key = "collect_thread_desc_sort",
                    title = stringResource(id = R.string.settings_collect_thread_desc_sort),
                    defaultChecked = false,
                    leadingIcon = {
                        LeadingIcon {
                            AvatarIcon(
                                icon = ImageVector.vectorResource(R.drawable.ms_sort),
                                size = Sizes.Small,
                                contentDescription = null,
                            )
                        }
                    },
                    summaryOn = stringResource(id = R.string.tip_collect_thread_desc_sort_on),
                    summaryOff = stringResource(id = R.string.tip_collect_thread_desc_sort)
                )
            }
            prefsItem {
                SwitchPref(
                    key = "show_both_username_and_nickname",
                    title = stringResource(id = R.string.title_show_both_username_and_nickname),
                    defaultChecked = false,
                ) {
                    LeadingIcon {
                        AvatarIcon(
                            icon = ImageVector.vectorResource(R.drawable.ms_verified),
                            size = Sizes.Small,
                            contentDescription = null,
                        )
                    }
                }
            }
            prefsItem {
                SwitchPref(
                    key = RecordBrowsingHistoryKey.name,
                    title = stringResource(R.string.record_browsing_history),
                    summary = stringResource(R.string.record_browsing_history_summary),
                    defaultChecked = true,
                    leadingIcon = {
                        LeadingIcon {
                            AvatarIcon(resId = R.drawable.ms_watch_later, size = Sizes.Small, contentDescription = null)
                        }
                    },
                )
            }
            prefsItem {
                SwitchPref(
                    key = "homePageShowHistoryForum",
                    title = stringResource(id = R.string.settings_home_page_show_history_forum),
                    defaultChecked = true,
                    leadingIcon = {
                        LeadingIcon {
                            AvatarIcon(
                                icon = ImageVector.vectorResource(R.drawable.ms_watch_later),
                                size = Sizes.Small,
                                contentDescription = null,
                            )
                        }
                    },
                )
            }
            prefsItem {
                SwitchPref(
                    key = "postOrReplyWarning",
                    title = stringResource(id = R.string.title_post_or_reply_warning),
                    defaultChecked = true,
                ) {
                    LeadingIcon {
                        AvatarIcon(
                            icon = ImageVector.vectorResource(R.drawable.ms_security_update_warning),
                            size = Sizes.Small,
                            contentDescription = null,
                        )
                    }
                }
            }
            prefsItem {
                SwitchPref(
                    key = "hideReply",
                    title = stringResource(id = R.string.title_hide_reply),
                    defaultChecked = false,
                ) {
                    LeadingIcon {
                        AvatarIcon(
                            icon = ImageVector.vectorResource(R.drawable.ms_speaker_notes_off),
                            size = Sizes.Small,
                            contentDescription = null,
                        )
                    }
                }
            }
            prefsItem {
                SwitchPref(
                    key = "doNotUsePhotoPicker",
                    title = stringResource(id = R.string.title_do_not_use_photo_picker),
                    summary = {
                        if (!isPhotoPickerAvailable()) {
                            context.getString(R.string.summary_photo_picker_not_supported)
                        } else if (it) {
                            context.getString(R.string.summary_do_not_use_photo_picker)
                        } else {
                            context.getString(R.string.summary_use_photo_picker)
                        }
                    },
                    defaultChecked = false,
                    leadingIcon = {
                        LeadingIcon {
                            AvatarIcon(
                                icon = ImageVector.vectorResource(R.drawable.ms_image_search),
                                size = Sizes.Small,
                                contentDescription = null,
                            )
                        }
                    },
                    enabled = isPhotoPickerAvailable()
                )
            }
            prefsItem {
                SwitchPref(key = "dimVisited", title = stringResource(R.string.dim_visited),
                    summary = { "保留浏览记录时生效" }, defaultChecked = false)
            }
            prefsItem {
                SwitchPref(key = "preferFresh", title = stringResource(R.string.prefer_fresh),
                    summary = { "刷新时将已读且没有新回复的帖子放到后面" }, defaultChecked = false)
            }
            prefsItem {
                SwitchPref(key = "foldReplies", title = stringResource(R.string.fold_replies),
                    summary = { "折叠重复文字以及超过 500 字的评论，可单独展开" }, defaultChecked = false)
            }
            prefsItem {
                ListPref(key = "oldPostDays", title = stringResource(R.string.old_post_days),
                    entries = mapOf("0" to "关闭", "30" to "30 天", "90" to "90 天", "180" to "180 天", "365" to "365 天"),
                    defaultValue = "0", useSelectedAsSummary = true)
            }
            prefsItem {
                SwitchPref(key = "hideOldPosts", title = "隐藏旧帖",
                    summary = { "设置期限后生效。关闭时只标记，置顶帖和精华页不受影响" }, defaultChecked = false)
            }
            prefsItem {
                ListPref(key = "hideReadDays", title = stringResource(R.string.hide_read_days),
                    entries = mapOf("0" to "关闭", "1" to "24 小时", "7" to "7 天", "30" to "30 天"),
                    defaultValue = "0", useSelectedAsSummary = true)
            }
            prefsItem {
                SwitchPref(key = "preloadGallery", title = stringResource(R.string.preload_gallery),
                    summary = { "在大图页停留时缓存前后一张原图，可能增加流量消耗" }, defaultChecked = false)
            }
            prefsItem {
                SwitchPref(key = "favoriteAlerts", title = stringResource(R.string.favorite_alerts),
                    summary = { "长按收藏帖开启追更，系统定期联网检查更新。需允许通知" }, defaultChecked = false)
            }
            prefsItem {
                SwitchPref(key = "doubleTapLike", title = stringResource(R.string.double_tap_like),
                    summary = { "双击评论正文点赞，单击仍可回复" }, defaultChecked = false)
            }
        }
    }
}