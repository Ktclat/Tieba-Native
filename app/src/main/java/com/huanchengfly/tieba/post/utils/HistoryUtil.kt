package com.huanchengfly.tieba.post.utils

import androidx.datastore.preferences.core.booleanPreferencesKey
import com.huanchengfly.tieba.post.App
import com.huanchengfly.tieba.post.dataStore
import com.huanchengfly.tieba.post.getBoolean
import com.huanchengfly.tieba.post.models.database.History
import com.huanchengfly.tieba.post.ui.page.settings.backup.BackupVisit
import com.huanchengfly.tieba.post.utils.extension.findFlow
import java.util.concurrent.Executors
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import org.litepal.LitePal
import org.litepal.crud.async.FindMultiExecutor
import org.litepal.extension.deleteAll
import org.litepal.extension.find
import org.litepal.extension.findAsync

internal val RecordBrowsingHistoryKey = booleanPreferencesKey("recordBrowsingHistory")

internal data class HistoryCursor(val timestamp: Long, val count: Int, val id: Long)

internal data class HistoryPageResult(val rows: List<History>, val next: HistoryCursor?)

object HistoryUtil {
    const val PAGE_SIZE = 100
    const val TYPE_FORUM = 1
    const val TYPE_THREAD = 2
    private const val ORDER = "timestamp DESC, count DESC, id DESC"

    // Clearing history must also clear visits that were already queued when the user confirmed.
    private val writer = Executors.newSingleThreadExecutor()
    private val clears = MutableStateFlow(0L)
    private val threadChanges = MutableStateFlow(0L)
    val clearVersion = clears.asStateFlow()

    // Legacy rows lack an owner. Never disclose them to a guessed account.
    internal fun owner(uid: String? = AccountUtil.currentAccount?.uid) = uid?.let { "uid:$it" } ?: "guest"

    fun deleteAll(includeLegacy: Boolean = false, account: String = owner()) {
        writer.submit {
            LitePal.deleteAll<History>("ownerKey = ?", account)
            if (includeLegacy) LitePal.deleteAll<History>("ownerKey IS NULL OR ownerKey = ''")
            clears.value += 1L
            threadChanges.value += 1L
        }.get()
    }

    internal fun delete(type: Int, id: Long, account: String = owner()) {
        writer.submit {
            val removed = LitePal.deleteAll<History>("ownerKey = ? AND type = ? AND id = ?", account, type.toString(), id.toString())
            if (removed > 0 && type == TYPE_THREAD) threadChanges.value += 1L
        }.get()
    }

    @JvmOverloads
    fun saveHistory(history: History, async: Boolean = true, account: String = owner()) {
        val write = writer.submit {
            if (!App.INSTANCE.dataStore.getBoolean(RecordBrowsingHistoryKey.name, true)) return@submit
            val existing = LitePal.where("ownerKey = ? AND type = ? AND data = ?", account, history.type.toString(), history.data)
                .findFirst(History::class.java)
            val visit = history.copy(
                ownerKey = account,
                timestamp = System.currentTimeMillis(),
                count = (existing?.count ?: 0) + 1,
            )
            if (existing == null) visit.saveThrows() else visit.update(existing.id)
            if (visit.type == TYPE_THREAD && visit.extras != existing?.extras) threadChanges.value += 1L
        }
        if (!async) write.get()
    }

    internal fun threadVisits(ids: List<String>, account: String = owner()): Flow<List<History>> =
        threadChanges.map { queryThreadVisits(ids, account) }.flowOn(Dispatchers.IO)

    // Wait behind history saves already queued by the thread screen before navigating back in.
    internal suspend fun latestThreadVisit(threadId: String, account: String = owner()): History? = withContext(Dispatchers.IO) {
        writer.submit<History?> { queryThreadVisits(listOf(threadId), account).firstOrNull() }.get()
    }

    private fun queryThreadVisits(ids: List<String>, account: String): List<History> =
        ids.distinct().chunked(500).flatMap { chunk ->
            val placeholders = chunk.joinToString(",") { "?" }
            LitePal.where("ownerKey = ? AND type = ? AND data IN ($placeholders)", account, TYPE_THREAD.toString(), *chunk.toTypedArray())
                .select("data", "extras", "timestamp").order(ORDER).find<History>()
        }

    internal suspend fun exportVisits(account: String = owner()): List<BackupVisit> = withContext(Dispatchers.IO) {
        writer.submit<List<BackupVisit>> {
            LitePal.where("ownerKey = ?", account).order(ORDER).find<History>().map {
                BackupVisit(it.title, it.data, it.type, it.timestamp, it.count, it.extras, it.avatar, it.username)
            }
        }.get()
    }

    internal suspend fun importVisits(visits: List<BackupVisit>, account: String = owner()) = withContext(Dispatchers.IO) {
        writer.submit {
            for (visit in visits) {
                val existing = LitePal.where("ownerKey = ? AND type = ? AND data = ?", account, visit.type.toString(), visit.data)
                    .findFirst(History::class.java)
                if (existing != null && existing.timestamp >= visit.timestamp) continue
                val row = History(visit.title, visit.data, visit.type, visit.timestamp,
                    maxOf(visit.count, existing?.count ?: 0), visit.extras, visit.avatar, visit.username, account)
                if (existing == null) row.saveThrows() else row.update(existing.id)
            }
            threadChanges.value += 1L
        }.get()
    }

    val all: List<History>
        get() = LitePal.where("ownerKey = ?", owner()).order(ORDER).limit(PAGE_SIZE).find<History>()

    fun getAll(type: Int): List<History> =
        LitePal.where("ownerKey = ? AND type = ?", owner(), type.toString()).order(ORDER).limit(PAGE_SIZE).find<History>()

    fun getAllAsync(type: Int): FindMultiExecutor<History> =
        LitePal.where("ownerKey = ? AND type = ?", owner(), type.toString()).order(ORDER).limit(PAGE_SIZE).findAsync<History>()

    fun getFlow(type: Int, page: Int): Flow<List<History>> =
        LitePal.where("ownerKey = ? AND type = ?", owner(), type.toString()).order(ORDER)
            .limit(PAGE_SIZE).offset(page * PAGE_SIZE).findFlow()

    internal fun search(type: Int, keyword: String, after: HistoryCursor?, account: String = owner()): HistoryPageResult {
        val query = keyword.trim()
        val predicates = mutableListOf("ownerKey = ?", "type = ?")
        val args = mutableListOf(account, type.toString())
        if (query.isNotEmpty()) {
            // instr treats %, _, quotes and backslashes as part of the search term.
            if (type == TYPE_THREAD) {
                predicates += "(instr(lower(title), lower(?)) > 0 OR instr(lower(username), lower(?)) > 0 OR data = ?)"
                args += listOf(query, query, query)
            } else {
                predicates += "(instr(lower(data), lower(?)) > 0 OR instr(lower(title), lower(?)) > 0)"
                args += listOf(query, query)
            }
        }
        if (after != null) {
            predicates += "(timestamp < ? OR (timestamp = ? AND count < ?) OR (timestamp = ? AND count = ? AND id < ?))"
            args += listOf(
                after.timestamp.toString(), after.timestamp.toString(), after.count.toString(),
                after.timestamp.toString(), after.count.toString(), after.id.toString(),
            )
        }
        val found = LitePal.where(predicates.joinToString(" AND "), *args.toTypedArray())
            .order(ORDER)
            .limit(PAGE_SIZE + 1)
            .find<History>()
        val rows = found.take(PAGE_SIZE)
        val next = if (found.size > PAGE_SIZE) {
            rows.last().let { HistoryCursor(it.timestamp, it.count, it.id) }
        } else null
        return HistoryPageResult(rows, next)
    }
}
