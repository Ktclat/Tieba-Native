package com.huanchengfly.tieba.post.ui.page.main.explore.personalized

import androidx.compose.runtime.Stable
import com.huanchengfly.tieba.post.App
import com.huanchengfly.tieba.post.dataStore
import com.huanchengfly.tieba.post.ui.models.feedId
import com.huanchengfly.tieba.post.ui.models.prioritizeUnread
import com.huanchengfly.tieba.post.utils.HistoryUtil
import com.huanchengfly.tieba.post.utils.RecordBrowsingHistoryKey
import com.huanchengfly.tieba.post.fromJson
import com.huanchengfly.tieba.post.models.ThreadHistoryInfoBean
import androidx.datastore.preferences.core.booleanPreferencesKey
import kotlinx.coroutines.flow.first
import com.huanchengfly.tieba.post.api.TiebaApi
import com.huanchengfly.tieba.post.api.models.AgreeBean
import com.huanchengfly.tieba.post.api.models.CommonResponse
import com.huanchengfly.tieba.post.api.models.protos.personalized.DislikeReason
import com.huanchengfly.tieba.post.api.retrofit.exception.getErrorMessage
import com.huanchengfly.tieba.post.arch.BaseViewModel
import com.huanchengfly.tieba.post.arch.CommonUiEvent
import com.huanchengfly.tieba.post.arch.ImmutableHolder
import com.huanchengfly.tieba.post.arch.PartialChange
import com.huanchengfly.tieba.post.arch.PartialChangeProducer
import com.huanchengfly.tieba.post.arch.UiEvent
import com.huanchengfly.tieba.post.arch.UiIntent
import com.huanchengfly.tieba.post.arch.UiState
import com.huanchengfly.tieba.post.arch.wrapImmutable
import com.huanchengfly.tieba.post.models.DislikeBean
import com.huanchengfly.tieba.post.repository.PersonalizedRepository
import com.huanchengfly.tieba.post.ui.models.ThreadItemData
import com.huanchengfly.tieba.post.ui.models.distinctById
import com.huanchengfly.tieba.post.utils.appPreferences
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.launch
import kotlinx.coroutines.flow.channelFlow
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.filterIsInstance
import kotlinx.coroutines.flow.flatMapConcat
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.merge
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.onStart
import javax.inject.Inject

// Retain a short scrollback across pulls, without limiting normal forward pagination.
internal const val REFRESH_HISTORY_LIMIT = 60

internal fun feedRequests(
    intents: Flow<PersonalizedUiIntent>,
    refresh: () -> Flow<PersonalizedPartialChange.Refresh>,
    loadMore: (PersonalizedUiIntent.LoadMore) -> Flow<PersonalizedPartialChange.LoadMore>,
): Flow<PersonalizedPartialChange> = channelFlow {
    var request: Job? = null
    var refreshing = false
    intents.collect { intent ->
        when (intent) {
            PersonalizedUiIntent.Refresh -> {
                if (refreshing && request?.isActive == true) return@collect
                // Stop the old page before publishing the new refresh start.
                request?.cancelAndJoin()
                refreshing = true
                request = launch { refresh().collect { send(it) } }
            }
            is PersonalizedUiIntent.LoadMore -> {
                if (request?.isActive == true) return@collect
                refreshing = false
                request = launch { loadMore(intent).collect { send(it) } }
            }
            else -> Unit
        }
    }
}

@Stable
@HiltViewModel
class PersonalizedViewModel @Inject constructor() :
    BaseViewModel<PersonalizedUiIntent, PersonalizedPartialChange, PersonalizedUiState, UiEvent>() {
    override fun createInitialState(): PersonalizedUiState = PersonalizedUiState()

    override fun createPartialChangeProducer(): PartialChangeProducer<PersonalizedUiIntent, PersonalizedPartialChange, PersonalizedUiState> =
        ExplorePartialChangeProducer

    override fun dispatchEvent(partialChange: PersonalizedPartialChange): UiEvent? =
        when (partialChange) {
            is PersonalizedPartialChange.Refresh.Failure -> CommonUiEvent.Toast(partialChange.error.getErrorMessage())
            is PersonalizedPartialChange.LoadMore.Failure -> CommonUiEvent.Toast(partialChange.error.getErrorMessage())
            else -> null
        }

    private object ExplorePartialChangeProducer : PartialChangeProducer<PersonalizedUiIntent, PersonalizedPartialChange, PersonalizedUiState> {
        @OptIn(ExperimentalCoroutinesApi::class)
        override fun toPartialChangeFlow(intentFlow: Flow<PersonalizedUiIntent>): Flow<PersonalizedPartialChange> =
            merge(
                feedRequests(intentFlow, ::produceRefreshPartialChange) { it.producePartialChange() },
                intentFlow.filterIsInstance<PersonalizedUiIntent.Dislike>().flatMapConcat { it.producePartialChange() },
                intentFlow.filterIsInstance<PersonalizedUiIntent.Agree>().flatMapConcat { it.producePartialChange() },
            )

        // Create the Retrofit call inside the flow so setup failures also reach catch.
        private fun feedPage(loadType: Int, page: Int): Flow<List<ThreadItemData>> = flow {
            emitAll(PersonalizedRepository.personalizedFlow(loadType, page))
        }.map { response ->
            val body = response.data_ ?: return@map emptyList()
            val blockVideo = App.INSTANCE.appPreferences.blockVideo
            val metadata = body.thread_personalized.associateBy { it.tid }
            val items = body.thread_list.mapNotNull { thread ->
                if (thread.ala_info != null || (blockVideo && thread.videoInfo != null)) return@mapNotNull null
                ThreadItemData(thread = thread.wrapImmutable(), personalized = metadata[thread.feedId]?.wrapImmutable())
            }
            val prefs = App.INSTANCE.dataStore.data.first()
            if (prefs[RecordBrowsingHistoryKey] == false || prefs[booleanPreferencesKey("preferFresh")] != true) {
                return@map items
            }
            // Sort only the incoming batch. A return from a thread must not move the list.
            val visits = HistoryUtil.threadVisits(items.map { it.thread.get { feedId.toString() } })
                .catch { if (it !is Exception) throw it else emit(emptyList()) }.first()
            prioritizeUnread(items, visits.mapNotNull { row ->
                val id = row.data.toLongOrNull() ?: return@mapNotNull null
                try { row.extras?.fromJson<ThreadHistoryInfoBean?>()?.let { id to it } }
                catch (_: com.google.gson.JsonParseException) { null }
            }.toMap())
        }

        private fun produceRefreshPartialChange(): Flow<PersonalizedPartialChange.Refresh> =
            feedPage(1, 1)
                .map<List<ThreadItemData>, PersonalizedPartialChange.Refresh> { PersonalizedPartialChange.Refresh.Success(it) }
                .onStart { emit(PersonalizedPartialChange.Refresh.Start) }
                .catch { emit(PersonalizedPartialChange.Refresh.Failure(it)) }

        private fun PersonalizedUiIntent.LoadMore.producePartialChange(): Flow<PersonalizedPartialChange.LoadMore> =
            feedPage(2, page)
                .map<List<ThreadItemData>, PersonalizedPartialChange.LoadMore> { PersonalizedPartialChange.LoadMore.Success(page, it) }
                .onStart { emit(PersonalizedPartialChange.LoadMore.Start) }
                .catch { emit(PersonalizedPartialChange.LoadMore.Failure(currentPage = page, error = it)) }

        private fun PersonalizedUiIntent.Dislike.producePartialChange(): Flow<PersonalizedPartialChange.Dislike> =
            TiebaApi.getInstance().submitDislikeFlow(
                DislikeBean(
                    threadId.toString(),
                    reasons.joinToString(",") { it.get { dislikeId }.toString() },
                    forumId?.toString(),
                    clickTime,
                    reasons.joinToString(",") { it.get { extra } },
                )
            ).map<CommonResponse, PersonalizedPartialChange.Dislike> { PersonalizedPartialChange.Dislike.Success(threadId) }
                .catch { emit(PersonalizedPartialChange.Dislike.Failure(threadId, it)) }
                .onStart { emit(PersonalizedPartialChange.Dislike.Start(threadId)) }

        private fun PersonalizedUiIntent.Agree.producePartialChange(): Flow<PersonalizedPartialChange.Agree> =
            TiebaApi.getInstance()
                .opAgreeFlow(
                    threadId.toString(), postId.toString(), hasAgree, objType = 3
                )
                .map<AgreeBean, PersonalizedPartialChange.Agree> {
                    PersonalizedPartialChange.Agree.Success(
                        threadId,
                        hasAgree xor 1
                    )
                }
                .catch { emit(PersonalizedPartialChange.Agree.Failure(threadId, hasAgree, it)) }
                .onStart { emit(PersonalizedPartialChange.Agree.Start(threadId, hasAgree xor 1)) }

    }
}

sealed interface PersonalizedUiIntent : UiIntent {
    data object Refresh : PersonalizedUiIntent

    data class LoadMore(val page: Int) : PersonalizedUiIntent

    data class Agree(
        val threadId: Long,
        val postId: Long,
        val hasAgree: Int
    ) : PersonalizedUiIntent

    data class Dislike(
        val forumId: Long?,
        val threadId: Long,
        val reasons: List<ImmutableHolder<DislikeReason>>,
        val clickTime: Long
    ) : PersonalizedUiIntent
}

sealed interface PersonalizedPartialChange : PartialChange<PersonalizedUiState> {
    sealed class Agree private constructor() : PersonalizedPartialChange {
        private fun List<ThreadItemData>.updateAgreeStatus(
            threadId: Long,
            hasAgree: Int,
        ): ImmutableList<ThreadItemData> {
            return map {
                val (threadInfo) = it.thread
                val newThreadInfo = if (threadInfo.feedId == threadId) {
                    if (threadInfo.agree != null) {
                        if (hasAgree != threadInfo.agree.hasAgree) {
                            if (hasAgree == 1) {
                                threadInfo.copy(
                                    agreeNum = threadInfo.agreeNum + 1,
                                    agree = threadInfo.agree.copy(
                                        agreeNum = threadInfo.agree.agreeNum + 1,
                                        diffAgreeNum = threadInfo.agree.diffAgreeNum + 1,
                                        hasAgree = 1
                                    )
                                )
                            } else {
                                threadInfo.copy(
                                    agreeNum = threadInfo.agreeNum - 1,
                                    agree = threadInfo.agree.copy(
                                        agreeNum = threadInfo.agree.agreeNum - 1,
                                        diffAgreeNum = threadInfo.agree.diffAgreeNum - 1,
                                        hasAgree = 0
                                    )
                                )
                            }
                        } else {
                            threadInfo
                        }
                    } else {
                        threadInfo.copy(
                            agreeNum = if (hasAgree == 1) threadInfo.agreeNum + 1 else threadInfo.agreeNum - 1
                        )
                    }
                } else {
                    threadInfo
                }
                it.copy(thread = newThreadInfo.wrapImmutable())
            }.toImmutableList()
        }

        override fun reduce(oldState: PersonalizedUiState): PersonalizedUiState =
            when (this) {
                is Start -> {
                    oldState.copy(data = oldState.data.updateAgreeStatus(threadId, hasAgree))
                }
                is Success -> {
                    oldState.copy(data = oldState.data.updateAgreeStatus(threadId, hasAgree))
                }
                is Failure -> {
                    oldState.copy(data = oldState.data.updateAgreeStatus(threadId, hasAgree))
                }
            }

        data class Start(
            val threadId: Long,
            val hasAgree: Int
        ) : Agree()

        data class Success(
            val threadId: Long,
            val hasAgree: Int
        ) : Agree()

        data class Failure(
            val threadId: Long,
            val hasAgree: Int,
            val error: Throwable
        ) : Agree()
    }

    sealed class Dislike private constructor() : PersonalizedPartialChange {
        override fun reduce(oldState: PersonalizedUiState): PersonalizedUiState =
            when (this) {
                is Start -> {
                    if (!oldState.hiddenThreadIds.contains(threadId)) {
                        oldState.copy(hiddenThreadIds = (oldState.hiddenThreadIds + threadId).toImmutableList())
                    } else {
                        oldState
                    }
                }
                is Success -> {
                    if (!oldState.hiddenThreadIds.contains(threadId)) {
                        oldState.copy(hiddenThreadIds = (oldState.hiddenThreadIds + threadId).toImmutableList())
                    } else {
                        oldState
                    }
                }
                is Failure -> oldState
            }

        data class Start(
            val threadId: Long,
        ) : Dislike()

        data class Success(
            val threadId: Long,
        ) : Dislike()

        data class Failure(
            val threadId: Long,
            val error: Throwable,
        ) : Dislike()
    }

    sealed class Refresh private constructor() : PersonalizedPartialChange {
        override fun reduce(oldState: PersonalizedUiState): PersonalizedUiState =
            when (this) {
                Start -> oldState.copy(isRefreshing = true, isLoadingMore = false, error = null)
                is Success -> {
                    val fresh = data.distinctById()
                    val ids = fresh.mapTo(HashSet()) { it.thread.get { feedId } }
                    val history = oldState.data.asSequence()
                        .filterNot { it.thread.get { feedId } in ids }
                        .take(REFRESH_HISTORY_LIMIT)
                        .toList()
                    oldState.copy(
                        isRefreshing = false,
                        error = null,
                        currentPage = 1,
                        data = (fresh + history).toImmutableList(),
                        refreshPosition = if (history.isEmpty()) 0 else fresh.size,
                        refreshCount = fresh.size,
                        refreshVersion = oldState.refreshVersion + 1,
                    )
                }

                is Failure -> oldState.copy(
                    isRefreshing = false,
                    error = error.wrapImmutable()
                )
            }

        data object Start : Refresh()

        data class Success(
            val data: List<ThreadItemData>,
        ) : Refresh()

        data class Failure(
            val error: Throwable,
        ) : Refresh()
    }

    sealed class LoadMore private constructor() : PersonalizedPartialChange {
        override fun reduce(oldState: PersonalizedUiState): PersonalizedUiState =
            when (this) {
                Start -> oldState.copy(isLoadingMore = true)
                is Success -> oldState.copy(
                    isLoadingMore = false,
                    error = null,
                    currentPage = currentPage,
                    data = (oldState.data + data).distinctById(),
                )

                is Failure -> oldState.copy(
                    isLoadingMore = false,
                    error = error.wrapImmutable()
                )
            }

        data object Start : LoadMore()

        data class Success(
            val currentPage: Int,
            val data: List<ThreadItemData>,
        ) : LoadMore()

        data class Failure(
            val currentPage: Int,
            val error: Throwable,
        ) : LoadMore()
    }
}

data class PersonalizedUiState(
    val isRefreshing: Boolean = true,
    val isLoadingMore: Boolean = false,
    val error: ImmutableHolder<Throwable>? = null,
    val currentPage: Int = 1,
    val data: ImmutableList<ThreadItemData> = persistentListOf(),
    val hiddenThreadIds: ImmutableList<Long> = persistentListOf(),
    val refreshPosition: Int = 0,
    val refreshVersion: Long = 0,
    val refreshCount: Int = 0,
): UiState
