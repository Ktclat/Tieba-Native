package com.huanchengfly.tieba.post.ui.page.reply

import com.huanchengfly.tieba.post.models.database.Draft
import com.huanchengfly.tieba.post.utils.AccountUtil
import kotlinx.coroutines.asCoroutineDispatcher
import kotlinx.coroutines.withContext
import org.litepal.LitePal
import com.huanchengfly.tieba.post.toMD5
import java.util.concurrent.Executors
import java.io.File
import android.net.Uri
import android.graphics.BitmapFactory
import com.huanchengfly.tieba.post.App
import kotlinx.coroutines.NonCancellable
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

    private fun folder(hash: String) = File(App.INSTANCE.noBackupFilesDir, "draft-images/" + hash.toMD5())
    private fun photos(hash: String) = folder(hash).listFiles().orEmpty()
        .filter { it.extension == "photo" }.sortedBy { it.name }

    suspend fun attachments(target: Target) = withContext(dispatcher) {
        photos(target.hash).map { Uri.fromFile(it).toString() } to File(folder(target.hash), "original").exists()
    }

    // Serialize media mutations with text edits and deletion, including an immediate back press.
    suspend fun attach(target: Target, editor: Editor, sources: List<Uri>) = withContext(dispatcher + NonCancellable) {
        val directory = folder(target.hash).apply { check(mkdirs() || isDirectory) }
        val existing = photos(target.hash)
        var index = existing.lastOrNull()?.nameWithoutExtension?.toIntOrNull() ?: 0
        val added = mutableListOf<File>()
        try {
            for (source in sources.distinct().take(MAX_POST_IMAGES - existing.size)) {
                require(source.scheme == "content")
                val file = File(directory, (++index).toString().padStart(6, '0') + ".photo")
                added += file
                requireNotNull(App.INSTANCE.contentResolver.openInputStream(source)).use { input ->
                    file.outputStream().buffered().use { output ->
                        val buffer = ByteArray(16384)
                        var size = 0L
                        while (true) {
                            val n = input.read(buffer)
                            if (n < 0) break
                            size += n
                            require(size <= 32L * 1024 * 1024)
                            output.write(buffer, 0, n)
                        }
                    }
                }
                val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                BitmapFactory.decodeFile(file.path, bounds)
                require(bounds.outWidth > 0 && bounds.outHeight > 0)
            }
            if (LitePal.where("hash = ?", target.hash).findFirst(Draft::class.java) == null) {
                Draft(target.hash, "").setDestination(Json.encodeToString(Editor.serializer(), editor)).saveThrows()
            }
            added.map { Uri.fromFile(it).toString() }
        } catch (e: Exception) {
            added.forEach { it.delete() }
            throw e
        }
    }

    fun removeImage(target: Target, uri: String) {
        worker.execute {
            photos(target.hash).firstOrNull { Uri.fromFile(it).toString() == uri }?.delete()
            if (photos(target.hash).isEmpty()) {
                folder(target.hash).deleteRecursively()
                LitePal.deleteAll(Draft::class.java, "hash = ? AND content = ?", target.hash, "")
            }
        }
    }

    fun original(target: Target, enabled: Boolean) {
        worker.execute {
            val flag = File(folder(target.hash), "original")
            if (!enabled) flag.delete()
            else if (photos(target.hash).isNotEmpty()) runCatching { flag.createNewFile() }
        }
    }

    @Synchronized
    fun save(target: Target, text: String, editor: Editor? = null) {
        if (pending.put(target.hash, Entry("", text, editor)) != null) return
        worker.execute {
            val latest = synchronized(this) { pending.remove(target.hash) } ?: return@execute
            if (latest.text.isEmpty() && photos(target.hash).isEmpty()) LitePal.deleteAll(Draft::class.java, "hash = ?", target.hash)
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

    suspend fun snapshot(accountId: String): List<Entry> = withContext(dispatcher) { entries(accountId).filter { it.text.isNotEmpty() } }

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
                val count = rows.sumOf { row -> storagePath(accountId, row.path)?.let { photos(it).size } ?: 0 }
                Item(key, title, if (count > 0) "[$count 张图片] $text" else text, editor)
            }
    }

    suspend fun delete(accountId: String, item: Item) = withContext(dispatcher) {
        val keys = if (item.editor.threadId == 0L) listOf("${item.path}:title", "${item.path}:content") else listOf(item.path)
        keys.mapNotNull { storagePath(accountId, it) }.forEach {
            folder(it).deleteRecursively()
            LitePal.deleteAll(Draft::class.java, "hash = ?", it)
        }
    }

    suspend fun clear(target: Target) = withContext(dispatcher + NonCancellable) {
        folder(target.hash).deleteRecursively()
        LitePal.deleteAll(Draft::class.java, "hash = ?", target.hash)
    }
}
