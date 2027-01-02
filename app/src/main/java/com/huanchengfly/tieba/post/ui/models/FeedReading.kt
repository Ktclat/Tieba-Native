package com.huanchengfly.tieba.post.ui.models

import androidx.compose.runtime.*
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.toImmutableList
import com.huanchengfly.tieba.post.ui.common.theme.compose.LocalDisplayPreferences
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.huanchengfly.tieba.post.api.models.protos.ThreadInfo
import com.huanchengfly.tieba.post.collectPreferenceAsState
import com.huanchengfly.tieba.post.dataStore
import com.huanchengfly.tieba.post.fromJson
import com.huanchengfly.tieba.post.models.ThreadHistoryInfoBean
import com.huanchengfly.tieba.post.utils.AccountUtil.LocalAccount
import com.huanchengfly.tieba.post.utils.HistoryUtil
import com.huanchengfly.tieba.post.utils.RecordBrowsingHistoryKey
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map

internal fun ThreadHistoryInfoBean.readLabel(current: Int): String {
    val number = floor?.toLongOrNull()?.takeIf { it > 0 }
    val delta = replyCount?.takeIf { it >= 0 && current > it }?.let { current - it }
    val label = if (number == null) "已读" else "读至 $number 楼"
    return if (delta == null) label else "$label · 新增 $delta 回复"
}

internal val ThreadInfo.feedId get() = id.takeIf { it > 0 } ?: threadId

@Composable
internal fun feedVisits(items: List<ThreadItemData>): Map<Long, ThreadHistoryInfoBean> {
    val owner = HistoryUtil.owner(LocalAccount.current?.uid)
    val enabled by LocalContext.current.dataStore.collectPreferenceAsState(RecordBrowsingHistoryKey, true)
    if (!enabled || items.isEmpty()) return emptyMap()
    val ids = remember(items) { items.map { it.thread.get { feedId.toString() } } }
    return key(owner) {
        val visits = remember(owner, ids) {
            HistoryUtil.threadVisits(ids, owner).map { rows ->
                buildMap<Long, ThreadHistoryInfoBean> {
                    for (row in rows) {
                        val id = row.data.toLongOrNull() ?: continue
                        val info = try { row.extras?.fromJson<ThreadHistoryInfoBean?>() }
                            catch (_: com.google.gson.JsonParseException) { null }
                        if (info != null) put(id, info.copy(visitedAt = row.timestamp))
                    }
                }
            }.catch {
                if (it is CancellationException || it !is Exception) throw it
                emit(emptyMap())
            }.flowOn(Dispatchers.IO)
        }
        visits.collectAsStateWithLifecycle(emptyMap()).value
    }
}

internal fun prioritizeUnread(
    items: List<ThreadItemData>,
    visits: Map<Long, ThreadHistoryInfoBean>,
): List<ThreadItemData> = items.sortedBy { row ->
    val post = row.thread.get()
    val read = visits[post.feedId]
    read != null && post.replyNum <= (read.replyCount ?: Int.MAX_VALUE)
}

private const val DAY = 86_400_000L

internal fun ThreadInfo.oldPost(days: Int, now: Long): Boolean =
    days > 0 && isTop != 1 && createTime > 0 && now - createTime * 1000L >= days * DAY

internal fun ThreadHistoryInfoBean.suppress(days: Int, now: Long, replies: Int): Boolean =
    days > 0 && visitedAt > 0 && now - visitedAt in 0 until days * DAY &&
        replyCount != null && replies <= replyCount

@Composable
internal fun filteredFeed(
    rows: ImmutableList<ThreadItemData>,
    visits: Map<Long, ThreadHistoryInfoBean>? = null,
    refresh: Long = 0,
): ImmutableList<ThreadItemData> {
    val prefs = LocalDisplayPreferences.current
    val cutoff = remember(refresh, prefs.hideReadDays, prefs.oldPostDays) { System.currentTimeMillis() }
    return remember(rows, visits, prefs.oldPostDays, prefs.hideOldPosts, prefs.hideReadDays, cutoff) {
        if ((!prefs.hideOldPosts || prefs.oldPostDays == 0) && (visits == null || prefs.hideReadDays == 0)) rows
        else rows.filterNot { row ->
            val thread = row.thread.get()
            (prefs.hideOldPosts && thread.oldPost(prefs.oldPostDays, cutoff)) ||
                (thread.isTop != 1 && visits?.get(thread.feedId)?.suppress(prefs.hideReadDays, cutoff, thread.replyNum) == true)
        }.toImmutableList()
    }
}
