package com.huanchengfly.tieba.post.utils

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringSetPreferencesKey
import com.huanchengfly.tieba.post.api.TiebaApi
import com.huanchengfly.tieba.post.api.models.GetForumListBean
import com.huanchengfly.tieba.post.dataStore
import java.time.LocalDate
import java.time.ZoneId
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withTimeoutOrNull

internal data class ForumSignProgress(
    val accountId: String?,
    val running: Boolean = true,
    val total: Int? = null,
    val processed: Int = 0,
    val signed: Int = 0,
    val forumName: String = "",
    val error: String? = null,
)

internal object ForumSignStatus {
    private val mutableProgress = MutableStateFlow<ForumSignProgress?>(null)
    val progress = mutableProgress.asStateFlow()

    private fun key(accountId: String) = stringSetPreferencesKey("signedForums/$accountId")

    private fun today() = LocalDate.now(ZoneId.of("Asia/Shanghai")).toString()

    fun signedForums(context: Context, accountId: String): Flow<Set<String>> =
        context.dataStore.data.map { signedForumsOn(it[key(accountId)].orEmpty(), today()) }
            .distinctUntilChanged()

    suspend fun confirm(context: Context, accountId: String, forumIds: Set<String>) {
        if (forumIds.isEmpty()) return
        context.dataStore.edit { prefs ->
            val date = today()
            val key = key(accountId)
            prefs[key] = signedForumsOn(prefs[key].orEmpty(), date) + forumIds + date
        }
    }

    suspend fun fetchServerStatus(context: Context, accountId: String): GetForumListBean? {
        if (AccountUtil.getLoginInfo()?.uid != accountId) return null
        val result = try {
            withTimeoutOrNull(8_000) { TiebaApi.getInstance().getForumListFlow().first() }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            null
        }
        if (AccountUtil.getLoginInfo()?.uid != accountId) return null
        confirm(context, accountId, result?.forumInfo.orEmpty()
            .filter { it.isSignIn == "1" }.map { it.forumId }.toSet())
        return result
    }

    fun begin(accountId: String?): Boolean {
        val current = mutableProgress.value
        return (current?.running != true) && mutableProgress.compareAndSet(current, ForumSignProgress(accountId))
    }

    fun publish(value: ForumSignProgress) {
        mutableProgress.value = value
    }
}

internal fun signedForumsOn(saved: Set<String>, date: String): Set<String> =
    if (date in saved) saved - date else emptySet()
