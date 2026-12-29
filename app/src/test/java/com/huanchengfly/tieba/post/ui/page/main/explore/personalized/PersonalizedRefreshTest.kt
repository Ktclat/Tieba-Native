package com.huanchengfly.tieba.post.ui.page.main.explore.personalized

import com.huanchengfly.tieba.post.api.models.protos.ThreadInfo
import com.huanchengfly.tieba.post.arch.wrapImmutable
import com.huanchengfly.tieba.post.ui.models.ThreadItemData
import com.huanchengfly.tieba.post.ui.page.main.explore.personalized.PersonalizedPartialChange.LoadMore
import com.huanchengfly.tieba.post.ui.page.main.explore.personalized.PersonalizedPartialChange.Refresh
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.Assert.*
import org.junit.Test

class PersonalizedRefreshTest {
    private fun row(id: Long) = ThreadItemData(
        ThreadInfo(id = id).wrapImmutable(), blocked = false, hidden = false
    )

    @Test fun repeatedRefreshKeepsUniqueBoundedHistoryAndDoesNotLimitPagination() {
        var state = PersonalizedUiState()
        repeat(500) { batch ->
            val start = batch * 19L + 1
            val page = (start..start + 19).map(::row)
            state = Refresh.Success(page + page.first()).reduce(Refresh.Start.reduce(state))
            val ids = state.data.map { it.thread.get { id } }
            assertEquals(start, ids.first())
            assertEquals(ids.distinct(), ids)
            assertTrue(ids.size <= 20 + REFRESH_HISTORY_LIMIT)
            assertEquals(if (batch == 0) 0 else 20, state.refreshPosition)
            assertFalse(state.isRefreshing)
        }
        val more = (10001L..10100L).map(::row)
        val next = LoadMore.Success(2, more).reduce(state)
        assertEquals(state.data.size + more.size, next.data.size)
    }

    @Test fun failureKeepsPostsAndRetryClearsError() {
        val loaded = Refresh.Success(listOf(row(1))).reduce(PersonalizedUiState())
        val failure = Refresh.Failure(IllegalStateException()).reduce(Refresh.Start.reduce(loaded))
        assertEquals(loaded.data, failure.data)
        assertFalse(failure.isRefreshing)
        val recovered = Refresh.Success(listOf(row(2))).reduce(Refresh.Start.reduce(failure))
        assertNull(recovered.error)
        assertEquals(2L, recovered.refreshVersion)
    }

    @Test fun pullCancelsOldPageAndCoalescesBurst() = runBlocking {
        val loading = CompletableDeferred<Unit>()
        val cancelled = CompletableDeferred<Unit>()
        val refreshing = CompletableDeferred<Unit>()
        val finish = CompletableDeferred<Unit>()
        var loads = 0
        var pulls = 0
        val intents = flow {
            emit(PersonalizedUiIntent.LoadMore(2))
            loading.await()
            emit(PersonalizedUiIntent.Refresh)
            refreshing.await()
            repeat(100) {
                emit(PersonalizedUiIntent.Refresh)
                emit(PersonalizedUiIntent.LoadMore(2))
            }
            finish.complete(Unit)
        }
        val changes = withTimeout(5000) {
            feedRequests(intents, refresh = {
                flow {
                    pulls++
                    assertTrue(cancelled.isCompleted)
                    emit(Refresh.Start)
                    refreshing.complete(Unit)
                    finish.await()
                    emit(Refresh.Success(listOf(row(5))))
                }
            }, loadMore = {
                flow {
                    loads++
                    emit(LoadMore.Start)
                    loading.complete(Unit)
                    try { awaitCancellation() } finally { cancelled.complete(Unit) }
                }
            }).toList()
        }
        assertEquals(1, loads)
        assertEquals(1, pulls)
        assertEquals(3, changes.size)
        val result = changes.fold(PersonalizedUiState()) { state, change -> change.reduce(state) }
        assertFalse(result.isLoadingMore || result.isRefreshing)
        assertEquals(1, result.currentPage)
    }
}
