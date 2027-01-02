package com.huanchengfly.tieba.post.ui.page.settings

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.huanchengfly.tieba.post.R
import com.huanchengfly.tieba.post.ui.page.destinations.*
import com.huanchengfly.tieba.post.utils.BlockRuleTarget
import com.ramcosta.composedestinations.navigation.DestinationsNavigator
import com.ramcosta.composedestinations.spec.Direction

private data class SettingLink(val label: Int, val keywords: String, val open: () -> Direction)

// Precomputed pinyin keeps search offline and avoids a runtime dictionary.
private fun settingsIndex(predictive: Boolean) = listOfNotNull(
        SettingLink(R.string.fold_replies, "重复 长评论") { HabitSettingsPageDestination(17) },
        SettingLink(R.string.double_tap_like, "手势 点赞") { HabitSettingsPageDestination(23) },
        SettingLink(R.string.favorite_alerts, "更新 提醒 消息") { HabitSettingsPageDestination(22) },
        SettingLink(R.string.preload_gallery, "预加载 大图 WiFi") { HabitSettingsPageDestination(21) },
        SettingLink(R.string.old_post_days, "反挖坟 隐藏旧帖 帖龄") { HabitSettingsPageDestination(18) },
        SettingLink(R.string.hide_read_days, "去重 已读过滤") { HabitSettingsPageDestination(20) },
        SettingLink(R.string.image_budget, "缓存空间 磁盘 容量") { MoreSettingsPageDestination(4) },
        SettingLink(R.string.dim_visited, "已读 淡化") { HabitSettingsPageDestination(15) },
        SettingLink(R.string.prefer_fresh, "未读 推荐去重") { HabitSettingsPageDestination(16) },
        SettingLink(R.string.cloud_forums, "云端 推荐 屏蔽 yunduan") { CloudForumSettingsPageDestination },
        SettingLink(R.string.crash_reports, "闪退 bengkuirizhi crash") { CrashReportsPageDestination },
        SettingLink(R.string.title_settings_custom, "gexinghua gxh") { CustomSettingsPageDestination() },
        SettingLink(R.string.title_custom_font_size, "zitidaxiao ztdx") { CustomSettingsPageDestination(0) },
        if (predictive) SettingLink(R.string.title_predictive_back, "yucexingfanhui ycxfh") { CustomSettingsPageDestination(1) } else null,
        SettingLink(R.string.settings_night_mode, "yejianmoshizhuti yjmszt") { CustomSettingsPageDestination(if (predictive) 2 else 1) },
        SettingLink(R.string.settings_app_icon, "yingyongtubiao yytb 桌面图标") { CustomSettingsPageDestination(if (predictive) 3 else 2) },
        SettingLink(R.string.title_settings_follow_system_night, "gensuixitongyejianmoshi gsxtyjms") { CustomSettingsPageDestination(if (predictive) 4 else 3) },
        SettingLink(R.string.tip_toolbar_primary_color, "dinglanyansegensuizhutise dlysgszts") { CustomSettingsPageDestination(if (predictive) 5 else 4) },
        SettingLink(R.string.thread_tabs_layout_title, "tiezibiaoqianbuju tzbqbj") { CustomSettingsPageDestination(if (predictive) 6 else 5) },
        SettingLink(R.string.settings_forum_single, "baliebiaodanliexianshi blbdlxs") { CustomSettingsPageDestination(if (predictive) 7 else 6) },
        SettingLink(R.string.title_floating_navigation_bar, "xuanfudibudaohanglan xfdbdhl 底栏 tab") { CustomSettingsPageDestination(if (predictive) 8 else 7) },
        SettingLink(R.string.hide_navigation_on_scroll, "gundongshizidongyincangdibudaohanglan gdszdycdbdhl 底栏 tab 自动隐藏") { CustomSettingsPageDestination(if (predictive) 9 else 8) },
        SettingLink(R.string.title_visible_main_tabs, "dibudaohangxiangmu dbdhxm") { CustomSettingsPageDestination(if (predictive) 10 else 9) },
        SettingLink(R.string.thread_swipe_author_title, "zuohuadakailouzhuzhuye zhdklzzy 手势 左滑") { CustomSettingsPageDestination(if (predictive) 11 else 10) },
        SettingLink(R.string.title_settings_read_habit, "shiyongxiguan syxg") { HabitSettingsPageDestination() },
        SettingLink(R.string.title_settings_image_load_type, "tupianjiazaishezhi tpjzsz") { HabitSettingsPageDestination(0) },
        SettingLink(R.string.title_settings_image_watermark, "tupiantianjiashuiyin tptjsy") { HabitSettingsPageDestination(1) },
        SettingLink(R.string.hide_thread_top_action, "yincangtiezikuaisuzhidinganniu yctzkszdan") { HabitSettingsPageDestination(2) },
        SettingLink(R.string.settings_image_darken_when_night_mode, "yejianmoshiyaansuolvetu yjmsyaslt") { HabitSettingsPageDestination(3) },
        SettingLink(R.string.title_settings_default_sort_type, "bamorenpaixufangshi bmrpxfs") { HabitSettingsPageDestination(4) },
        SettingLink(R.string.settings_forum_fab_function, "bayemianxuanfuanniugongneng bymxfangn") { HabitSettingsPageDestination(5) },
        SettingLink(R.string.title_hide_media, "shouqitieziliebiaodetupianheshipin sqtzlbdtphsp") { HabitSettingsPageDestination(6) },
        SettingLink(R.string.settings_collect_thread_see_lz, "shoucangtiezidongkaiqizhikanlouzhu sctzdkqzklz") { HabitSettingsPageDestination(7) },
        SettingLink(R.string.settings_collect_thread_desc_sort, "shoucangtiezidongkaiqidaoxuliulan sctzdkqdxll") { HabitSettingsPageDestination(8) },
        SettingLink(R.string.title_show_both_username_and_nickname, "tongshixianshiyonghuminghenicheng tsxsyhmhnc") { HabitSettingsPageDestination(9) },
        SettingLink(R.string.record_browsing_history, "baoliuliulanjilu bllljl 历史记录 lsjl 浏览历史") { HabitSettingsPageDestination(10) },
        SettingLink(R.string.settings_home_page_show_history_forum, "zaijinbaxianshizuijinguangdeba zjbxszjgdb") { HabitSettingsPageDestination(11) },
        SettingLink(R.string.title_post_or_reply_warning, "huifushibaishixianshiguanfangrukou hfsbsxsgfrk") { HabitSettingsPageDestination(12) },
        SettingLink(R.string.title_hide_reply, "yincanghuitierukou ychtrk") { HabitSettingsPageDestination(13) },
        SettingLink(R.string.title_do_not_use_photo_picker, "bushiyongyuanshengzhaopianxuanzeqi bsyyszpxzq") { HabitSettingsPageDestination(14) },
        SettingLink(R.string.title_oksign, "yijianqiandao yjqd") { OKSignSettingsPageDestination() },
        SettingLink(R.string.title_oksign_slow_mode, "mansumoshi msms") { OKSignSettingsPageDestination(0) },
        SettingLink(R.string.title_oksign_use_official_oksign, "shiyongguanfangyijianqiandao sygfyjqd") { OKSignSettingsPageDestination(1) },
        SettingLink(R.string.title_auto_sign, "zidongqiandao zdqd") { OKSignSettingsPageDestination(2) },
        SettingLink(R.string.title_auto_sign_time, "zidongqiandaoshijian zdqdsj") { OKSignSettingsPageDestination(3) },
        SettingLink(R.string.title_ignore_battery_optimization, "hulve“dianchiyouhua” hl“dcyh”") { OKSignSettingsPageDestination(4) },
        SettingLink(R.string.title_settings_more, "gengduo gd") { MoreSettingsPageDestination() },
        SettingLink(R.string.title_use_webview, "shiyongneizhiliulanqi synzllq") { MoreSettingsPageDestination(0) },
        SettingLink(R.string.title_use_custom_tabs, "shiyongliulanqibiaoqianye syllqbqy") { MoreSettingsPageDestination(1) },
        SettingLink(R.string.title_clear_picture_cache, "qingchutupianhuancun qctphc") { MoreSettingsPageDestination(2) },
        SettingLink(R.string.title_about, "guanyu gy") { MoreSettingsPageDestination(3) },
        SettingLink(R.string.title_theme, "zhutixuanze ztxz 颜色 配色 莫奈 壁纸 薰衣草 zt monet") { AppThemePageDestination },
        SettingLink(R.string.backup_title, "beifenyuhuifu bfyhf 导出 导入") { LocalBackupPageDestination },
        SettingLink(R.string.title_block_settings, "pingbishezhi pbsz 黑名单 正则 zz") { BlockSettingsPageDestination },
        SettingLink(R.string.offline_threads, "lixiantiezi lxtz 存储 容量 缓存") { OfflineThreadsPageDestination },
        SettingLink(R.string.block_rules_forum, "bamingguize bmgz 屏蔽吧名") { BlockRuleEditorPageDestination(BlockRuleTarget.FORUM) },
        SettingLink(R.string.block_rules_user, "yonghumingguize yhmgz 屏蔽用户") { BlockRuleEditorPageDestination(BlockRuleTarget.USER) },
        SettingLink(R.string.block_rules_comment, "pinglunzhengwenguize plzwgz 屏蔽评论") { BlockRuleEditorPageDestination(BlockRuleTarget.COMMENT) },
)

@Composable
internal fun SettingsSearch(navigator: DestinationsNavigator, dismiss: () -> Unit) {
    var query by rememberSaveable { mutableStateOf("") }
    val context = LocalContext.current
    val links = remember { settingsIndex(android.os.Build.VERSION.SDK_INT >= 34) }
    val results = remember(query, links, context) {
        val term = query.filterNot(Char::isWhitespace).lowercase()
        links.filter { context.getString(it.label).contains(term, true) || it.keywords.contains(term) }
    }
    androidx.activity.compose.BackHandler(onBack = dismiss)
    Column(Modifier.fillMaxSize().safeDrawingPadding().imePadding().padding(horizontal = 16.dp)) {
        val focus = remember { androidx.compose.ui.focus.FocusRequester() }
        Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
            OutlinedTextField(
                value = query, onValueChange = { query = it }, singleLine = true,
                modifier = Modifier.weight(1f).focusRequester(focus),
                label = { Text("搜索设置") },
                placeholder = { Text("中文、拼音或首字母") },
            )
            TextButton(onClick = dismiss) { Text("取消") }
        }
        LaunchedEffect(Unit) { focus.requestFocus() }
        if (results.isEmpty()) Text("没有匹配的设置", Modifier.padding(vertical = 16.dp))
        key(query) {
            LazyColumn(Modifier.fillMaxWidth().weight(1f)) {
                items(results) { link ->
                    ListItem(headlineContent = { Text(stringResource(link.label)) },
                        modifier = Modifier.clickable { dismiss(); navigator.navigate(link.open()) })
                }
            }
        }
    }
}
