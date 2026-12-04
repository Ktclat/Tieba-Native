package com.huanchengfly.tieba.post.ui.page.reply

import com.huanchengfly.tieba.post.models.database.Draft
import com.huanchengfly.tieba.post.utils.AccountUtil
import kotlinx.coroutines.asCoroutineDispatcher
import kotlinx.coroutines.withContext
import org.litepal.LitePal
import com.huanchengfly.tieba.post.toMD5
import java.util.concurrent.Executors
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

internal object ReplyDrafts {
    data class Target(val hash: String, val legacyHash: String?, val accountId: String)

    @Serializable
    data class Editor(
        val forumId: Long,
        val forumName: String,
        val threadId: Long,
        val postId: Long? = null,
        val subPostId: Long? = null,
        val replyUserId: Long? = null,
        val replyUserName: String? = null,
        val replyUserPortrait: String? = null,
    )

    @Serializable
    data class Entry(val path: String, val text: String, val editor: Editor? = null)

    data class Item(val path: String, val title: String, val body: String, val editor: Editor)

    private val worker = Executors.newSingleThreadExecutor()
    private val dispatcher = worker.asCoroutineDispatcher()
    private val pending = mutableMapOf<String, Entry>()

    fun target(accountId: String, threadId: Long, postId: Long?, subPostId: Long?): Target {
        val path = "${threadId}_${postId?.takeIf { it > 0 }}_${subPostId?.takeIf { it > 0 }}"
        return Target("reply:${accountId}:$path", path.toMD5(), accountId)
    }

    fun threadTarget(accountId: String, forumId: Long, title: Boolean = false): Target =
        Target("thread:$accountId:$forumId:${if (title) "title" else "content"}", null, accountId)

    suspend fun read(target: Target): String? = withContext(dispatcher) {
        LitePal.where("hash = ?", target.hash).findFirst(Draft::class.java)?.content ?: run {
            // The previous schema did not store an owner. Claim it only on a single-account device.
            if (target.legacyHash == null || AccountUtil.allAccounts.singleOrNull()?.uid != target.accountId) return@run null
            val previous = LitePal.where("hash = ?", target.legacyHash).findFirst(Draft::class.java)
            if (previous != null) previous.setHash(target.hash).save()
            previous?.content
        }
    }

    @Synchronized
    fun save(target: Target, text: String, editor: Editor? = null) {
        if (pending.put(target.hash, Entry("", text, editor)) != null) return
        worker.execute {
            val latest = synchronized(this) { pending.remove(target.hash) } ?: return@execute
            if (latest.text.isEmpty()) LitePal.deleteAll(Draft::class.java, "hash = ?", target.hash)
            else {
                val draft = Draft(target.hash, latest.text)
                latest.editor?.let { draft.setDestination(Json.encodeToString(Editor.serializer(), it)) }
                draft.saveOrUpdate("hash = ?", target.hash)
            }
        }
    }

    private fun paths(accountId: String) = listOf("reply:$accountId:" to "reply:", "thread:$accountId:" to "thread:")

    private fun entries(accountId: String): List<Entry> {
        val prefixes = paths(accountId)
        return LitePal.where("hash LIKE ? OR hash LIKE ?", "${prefixes[0].first}%", "${prefixes[1].first}%")
            .order("id DESC").find(Draft::class.java).mapNotNull { row ->
                val (owner, kind) = prefixes.firstOrNull { row.hash.startsWith(it.first) } ?: return@mapNotNull null
                val path = kind + row.hash.removePrefix(owner)
                val editor = row.destination?.let { runCatching { Json.decodeFromString<Editor>(it) }.getOrNull() }
                Entry(path, row.content, editor)
            }
    }

    suspend fun snapshot(accountId: String): List<Entry> = withContext(dispatcher) { entries(accountId) }

    private fun storagePath(accountId: String, path: String): String? {
        val kind = path.substringBefore(':')
        legacyEditor(path) ?: return null
        return "$kind:$accountId:${path.substringAfter(':')}"
    }

    fun isValidEntry(entry: Entry): Boolean =
        entry.text.isNotEmpty() && legacyEditor(entry.path) != null &&
            (entry.editor == null || matchesEditor(entry.path, entry.editor))

    suspend fun restore(accountId: String, entries: List<Entry>) = withContext(dispatcher) {
        entries.asReversed().forEach { entry ->
            val hash = storagePath(accountId, entry.path) ?: return@forEach
            if (LitePal.where("hash = ?", hash).findFirst(Draft::class.java) == null) {
                val editor = entry.editor?.takeIf { matchesEditor(entry.path, it) }
                val draft = Draft(hash, entry.text)
                editor?.let { draft.setDestination(Json.encodeToString(Editor.serializer(), it)) }
                draft.saveThrows()
            }
        }
    }

    private fun matchesEditor(path: String, editor: Editor): Boolean {
        val key = legacyEditor(path) ?: return false
        return if (key.threadId == 0L) editor.threadId == 0L && editor.forumId == key.forumId
        else key.threadId == editor.threadId &&
            key.postId == editor.postId?.takeIf { it > 0 } && key.subPostId == editor.subPostId?.takeIf { it > 0 }
    }

    private fun legacyEditor(path: String): Editor? {
        val pieces = path.substringAfter(':').split(if (path.startsWith("thread:")) ':' else '_')
        val firstId = pieces.firstOrNull()?.toLongOrNull()?.takeIf { it > 0 } ?: return null
        return when {
            path.startsWith("thread:") && pieces.size == 2 && pieces[1] in setOf("title", "content") ->
                Editor(firstId, "", 0)
            path.startsWith("reply:") && pieces.size == 3 &&
                pieces.drop(1).all { it == "null" || (it.toLongOrNull() ?: 0) > 0 } ->
                Editor(0, "", firstId, pieces[1].toLongOrNull(), pieces[2].toLongOrNull())
            else -> null
        }
    }

    suspend fun list(accountId: String): List<Item> = withContext(dispatcher) {
        entries(accountId).groupBy { if (it.path.startsWith("thread:")) it.path.substringBeforeLast(':') else it.path }
            .mapNotNull { (key, rows) ->
                val editor = rows.firstNotNullOfOrNull { it.editor?.takeIf { value -> matchesEditor(it.path, value) } }
                    ?: legacyEditor(rows.first().path) ?: return@mapNotNull null
                val title = rows.firstOrNull { it.path.endsWith(":title") }?.text.orEmpty()
                val text = rows.firstOrNull { !it.path.endsWith(":title") }?.text.orEmpty()
                Item(key, title, text, editor)
            }
    }

    suspend fun delete(accountId: String, item: Item) = withContext(dispatcher) {
        val keys = if (item.editor.threadId == 0L) listOf("${item.path}:title", "${item.path}:content") else listOf(item.path)
        keys.mapNotNull { storagePath(accountId, it) }.forEach { LitePal.deleteAll(Draft::class.java, "hash = ?", it) }
    }

    suspend fun clear(target: Target) = withContext(dispatcher) {
        LitePal.deleteAll(Draft::class.java, "hash = ?", target.hash)
    }
}
