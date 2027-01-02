@file:OptIn(androidx.compose.ui.ExperimentalComposeUiApi::class)
package com.huanchengfly.tieba.post.ui.page.settings.more

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.res.vectorResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.huanchengfly.tieba.post.BuildConfig
import com.huanchengfly.tieba.post.R
import com.huanchengfly.tieba.post.dataStore
import com.huanchengfly.tieba.post.ui.common.prefs.PrefsScreen
import com.huanchengfly.tieba.post.ui.common.prefs.dependNot
import com.huanchengfly.tieba.post.ui.common.prefs.widgets.SwitchPref
import com.huanchengfly.tieba.post.ui.common.prefs.widgets.TextPref
import com.huanchengfly.tieba.post.ui.page.destinations.AboutPageDestination
import com.huanchengfly.tieba.post.ui.page.settings.LeadingIcon
import com.huanchengfly.tieba.post.ui.widgets.compose.AvatarIcon
import com.huanchengfly.tieba.post.ui.widgets.compose.BackNavigationIcon
import com.huanchengfly.tieba.post.ui.widgets.compose.LocalSnackbarHostState
import com.huanchengfly.tieba.post.ui.widgets.compose.MyScaffold
import com.huanchengfly.tieba.post.ui.widgets.compose.Sizes
import com.huanchengfly.tieba.post.ui.widgets.compose.TitleCentredToolbar
import com.huanchengfly.tieba.post.utils.ImageCacheUtil
import com.ramcosta.composedestinations.annotation.Destination
import com.ramcosta.composedestinations.navigation.DestinationsNavigator
import kotlinx.coroutines.launch

@Destination
@Composable
fun MoreSettingsPage(
    navigator: DestinationsNavigator,
    highlight: Int = -1,
) {
    val coroutineScope = rememberCoroutineScope()
    MyScaffold(
        backgroundColor = Color.Transparent,
        topBar = {
            TitleCentredToolbar(
                title = {
                    Text(
                        text = stringResource(id = R.string.title_settings_more),
                        fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleLarge
                    )
                },
                navigationIcon = {
                    BackNavigationIcon(onBackPressed = { navigator.navigateUp() })
                }
            )
        },
    ) { paddingValues ->
        val snackbarHostState = LocalSnackbarHostState.current
        val context = LocalContext.current
        var cacheSize by remember { mutableStateOf("计算中…") }
        var parts by remember { mutableStateOf(emptyMap<ImageCacheUtil.Part, Long>()) }
        var confirmClear by remember { mutableStateOf(false) }
        var clearing by remember { mutableStateOf(false) }
        LaunchedEffect(clearing) {
            if (!clearing) cacheSize = try {
                parts = ImageCacheUtil.sizes(context)
                android.text.format.Formatter.formatFileSize(context, parts.values.sum())
            }
                catch (e: kotlinx.coroutines.CancellationException) { throw e }
                catch (_: Exception) { "暂不可用" }
        }
        if (confirmClear) {
            var selected by remember { mutableStateOf(ImageCacheUtil.Part.entries.toSet()) }
            androidx.compose.material3.AlertDialog(
                onDismissRequest = { confirmClear = false },
                title = { Text("清理图片缓存") },
                text = {
                    androidx.compose.foundation.layout.Column {
                        Text("不会删除离线帖子、草稿或相册图片。")
                        ImageCacheUtil.Part.entries.forEach { part ->
                            androidx.compose.material3.ListItem(
                                headlineContent = { Text(part.title) },
                                supportingContent = { Text(android.text.format.Formatter.formatFileSize(context, parts[part] ?: 0L)) },
                                trailingContent = {
                                    androidx.compose.material3.Checkbox(part in selected, { enabled ->
                                        selected = if (enabled) selected + part else selected - part
                                    })
                                }
                            )
                        }
                    }
                },
                confirmButton = {
                    androidx.compose.material3.TextButton(enabled = selected.isNotEmpty(), onClick = {
                        confirmClear = false
                        val requested = selected
                        coroutineScope.launch {
                            if (clearing) return@launch
                            clearing = true
                            val message = try {
                                ImageCacheUtil.clear(context, requested)
                                context.getString(R.string.toast_clear_picture_cache_success)
                            } catch (e: kotlinx.coroutines.CancellationException) { throw e }
                            catch (_: Exception) { "部分缓存未能清除" }
                            finally { clearing = false }
                            snackbarHostState.showSnackbar(message)
                        }
                    }) { Text("清理") }
                },
                dismissButton = { androidx.compose.material3.TextButton(onClick = { confirmClear = false }) { Text("取消") } }
            )
        }
        PrefsScreen(
            highlight = highlight,
            dataStore = LocalContext.current.dataStore,
            dividerThickness = 0.dp,
            modifier = Modifier
                .padding(paddingValues)
                .fillMaxSize(),
        ) {
            prefsItem {
                SwitchPref(
                    leadingIcon = {
                        LeadingIcon {
                            AvatarIcon(
                                icon = ImageVector.vectorResource(id = R.drawable.ms_web),
                                size = Sizes.Small,
                                contentDescription = null,
                            )
                        }
                    },
                    key = "use_webview",
                    title = stringResource(id = R.string.title_use_webview),
                    defaultChecked = true,
                    summary = {
                        if (it) stringResource(id = R.string.tip_use_webview_on)
                        else stringResource(id = R.string.tip_use_webview)
                    },
                )
            }
            prefsItem {
                SwitchPref(
                    leadingIcon = {
                        LeadingIcon {
                            AvatarIcon(
                                icon = ImageVector.vectorResource(id = R.drawable.ms_today),
                                size = Sizes.Small,
                                contentDescription = null,
                            )
                        }
                    },
                    enabled = dependNot(key = "use_webview", defaultValue = true),
                    key = "use_custom_tabs",
                    title = stringResource(id = R.string.title_use_custom_tabs),
                    defaultChecked = true,
                    summary = {
                        if (it) stringResource(id = R.string.tip_use_custom_tab_on)
                        else stringResource(id = R.string.tip_use_custom_tab)
                    },
                )
            }
            prefsItem {
                TextPref(
                    leadingIcon = {
                        LeadingIcon {
                            AvatarIcon(
                                icon = ImageVector.vectorResource(R.drawable.ms_offline_bolt),
                                size = Sizes.Small,
                                contentDescription = null,
                            )
                        }
                    },
                    enabled = !clearing,
                    title = stringResource(id = R.string.title_clear_picture_cache),
                    onClick = { confirmClear = true },
                    summary = stringResource(id = R.string.tip_cache, cacheSize)
                )
            }
            prefsItem {
                TextPref(
                    leadingIcon = {
                        LeadingIcon {
                            AvatarIcon(
                                icon = ImageVector.vectorResource(R.drawable.ms_info),
                                size = Sizes.Small,
                                contentDescription = null,
                            )
                        }
                    },
                    enabled = true,
                    title = stringResource(id = R.string.title_about),
                    onClick = {
                        navigator.navigate(AboutPageDestination)
                    },
                    summary = stringResource(id = R.string.tip_about, BuildConfig.VERSION_NAME)
                )
            }
            prefsItem {
                com.huanchengfly.tieba.post.ui.common.prefs.widgets.ListPref(
                    key = "imageCacheBudget", title = stringResource(R.string.image_budget),
                    entries = mapOf("0" to "自动", "128" to "128 MB", "256" to "256 MB", "512" to "512 MB", "1024" to "1 GB"),
                    defaultValue = "0", useSelectedAsSummary = true,
                    onValueChange = { value ->
                        context.getSharedPreferences("image-storage", 0).edit().putInt("limitMB", value.toInt()).apply()
                    },
                )
            }
        }
    }
}