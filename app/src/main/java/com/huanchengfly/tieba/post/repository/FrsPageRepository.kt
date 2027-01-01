package com.huanchengfly.tieba.post.repository

import com.huanchengfly.tieba.post.App
import com.huanchengfly.tieba.post.api.TiebaApi
import com.huanchengfly.tieba.post.api.models.protos.frsPage.FrsPageResponse
import com.huanchengfly.tieba.post.api.models.protos.threadList.ThreadListResponse
import com.huanchengfly.tieba.post.api.retrofit.exception.TiebaUnknownException
import com.huanchengfly.tieba.post.utils.appPreferences
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onEach

// The preferences use 0 for reply time. On hot-enabled forums wire value 0 means hot.
internal fun forumWireSort(value: Int) = if (value == 0) 6 else value

object FrsPageRepository {
    private const val MAX_CACHED_PAGES = 16
    private val cacheLock = Any()
    private val cachedPages = object : LinkedHashMap<String, FrsPageResponse>(
        MAX_CACHED_PAGES, 0.75f, true
    ) {
        override fun removeEldestEntry(
            eldest: MutableMap.MutableEntry<String, FrsPageResponse>?
        ): Boolean = size > MAX_CACHED_PAGES
    }

    fun frsPage(
        forumName: String,
        page: Int,
        loadType: Int,
        sortType: Int,
        goodClassifyId: Int? = null,
        forceNew: Boolean = false,
    ): Flow<FrsPageResponse> {
        val hash = "${com.huanchengfly.tieba.post.utils.AccountUtil.currentAccount?.uid}_${forumName}_${page}_${loadType}_${sortType}_${goodClassifyId}"
        if (!forceNew) {
            val cached = synchronized(cacheLock) { cachedPages[hash] }
            if (cached != null) return flowOf(cached)
        }
        return TiebaApi.getInstance().frsPage(forumName, page, loadType, forumWireSort(sortType), goodClassifyId)
            .map { response ->
                if (response.data_ == null) throw TiebaUnknownException
                val userById = response.data_.user_list.associateBy { it.id }
                val threadList = response.data_.thread_list
                    .map { threadInfo ->
                        threadInfo.copy(
                            author = userById.resolveAuthor(threadInfo.author, threadInfo.authorId),
                            lastReplyer = userById.resolveAuthor(threadInfo.lastReplyer, 0L),
                        )
                    }
                    .filter { !App.INSTANCE.appPreferences.blockVideo || it.videoInfo == null }
                    .filter { it.ala_info == null } // 去他妈的直播
                response.copy(data_ = response.data_.copy(thread_list = threadList))
            }
            .onEach { result ->
                synchronized(cacheLock) { cachedPages[hash] = result }
            }
    }

    fun threadList(
        forumId: Long,
        forumName: String,
        page: Int,
        sortType: Int,
        threadIds: String = "",
    ): Flow<ThreadListResponse> =
        TiebaApi.getInstance()
            .threadList(forumId, forumName, page, forumWireSort(sortType), threadIds)
            .map { response ->
                if (response.data_ == null) throw TiebaUnknownException
                val userById = response.data_.user_list.associateBy { it.id }
                val threadList = response.data_.thread_list
                    .map { threadInfo ->
                        threadInfo.copy(
                            author = userById.resolveAuthor(threadInfo.author, threadInfo.authorId),
                            lastReplyer = userById.resolveAuthor(threadInfo.lastReplyer, 0L),
                        )
                    }
                    .filter { !App.INSTANCE.appPreferences.blockVideo || it.videoInfo == null }
                    .filter { it.ala_info == null } // 去他妈的直播
                response.copy(data_ = response.data_.copy(thread_list = threadList))
            }
}