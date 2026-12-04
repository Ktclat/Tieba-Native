package com.huanchengfly.tieba.post.ui.page.offline

import android.content.Context
import android.net.Uri
import android.util.AtomicFile
import com.github.panpf.sketch.request.DownloadRequest
import com.github.panpf.sketch.request.DownloadResult
import com.github.panpf.sketch.request.execute
import com.huanchengfly.tieba.post.toMD5
import java.io.File
import java.io.IOException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

@Serializable
internal data class OfflineBody(val text: String = "", val image: String? = null)

@Serializable
internal data class OfflineReply(val author: String, val body: String)

@Serializable
internal data class OfflineFloor(
    val number: Int,
    val author: String,
    val body: List<OfflineBody>,
    val replies: List<OfflineReply> = emptyList(),
)

@Serializable
internal data class OfflineThread(
    val id: Long,
    val title: String,
    val forum: String,
    val savedAt: Long,
    val floors: List<OfflineFloor>,
)

internal object OfflineThreads {
    private const val LIMIT_BYTES = 96L * 1024 * 1024
    private const val IMAGE_BYTES = 12L * 1024 * 1024
    private val writer = Mutex()

    private fun root(context: Context, account: String?) =
        File(context.filesDir, "offline_threads/" + Uri.encode(account ?: "guest"))

    private fun directory(context: Context, account: String?, id: Long) = File(root(context, account), id.toString())

    private fun read(directory: File): OfflineThread? = runCatching {
        Json.decodeFromString<OfflineThread>(
            AtomicFile(File(directory, "thread.json")).openRead().bufferedReader().use { it.readText() },
        )
    }.getOrNull()

    suspend fun list(context: Context, account: String?): List<OfflineThread> = withContext(Dispatchers.IO) {
        root(context, account).listFiles().orEmpty().mapNotNull(::read).sortedByDescending { it.savedAt }
    }

    suspend fun get(context: Context, account: String?, id: Long): OfflineThread? = withContext(Dispatchers.IO) {
        read(directory(context, account, id))?.takeIf { it.id == id }
    }

    fun image(context: Context, account: String?, id: Long, key: String): Uri =
        Uri.fromFile(File(directory(context, account, id), key))

    suspend fun delete(context: Context, account: String?, id: Long) = withContext(Dispatchers.IO) {
        writer.withLock { directory(context, account, id).deleteRecursively() }
    }

    suspend fun save(context: Context, account: String?, snapshot: OfflineThread): Int = withContext(Dispatchers.IO) {
        writer.withLock {
            val root = root(context, account)
            val directory = directory(context, account, snapshot.id).apply { mkdirs() }
            val remaining = LIMIT_BYTES - root.walkTopDown().filter(File::isFile).sumOf(File::length)
            var budget = remaining
            val added = mutableListOf<File>()
            val urls = snapshot.floors.flatMap { it.body }.mapNotNull { it.image }.distinct()
            val stored = mutableMapOf<String, String>()
            try {
                for (url in urls) {
                    if (Uri.parse(url).scheme !in setOf("http", "https")) continue
                    val name = "image-${url.toMD5()}"
                    val file = File(directory, name)
                    if (file.isFile && file.length() > 0) {
                        stored[url] = name
                        continue
                    }
                    val maxBytes = minOf(budget, IMAGE_BYTES)
                    if (maxBytes <= 0) continue
                    val result = DownloadRequest(context, url).execute() as? DownloadResult.Success ?: continue
                    val temp = File(directory, "$name.part")
                    try {
                        var written = 0L
                        result.data.data.newInputStream().use { input ->
                            temp.outputStream().buffered().use { output ->
                                val buffer = ByteArray(8192)
                                var read: Int
                                while (input.read(buffer).also { read = it } != -1) {
                                    written += read
                                    if (written > maxBytes) throw IOException("Offline image exceeds available storage")
                                    output.write(buffer, 0, read)
                                }
                            }
                        }
                        if (written > 0 && temp.renameTo(file)) {
                            budget -= written
                            added += file
                            stored[url] = name
                        }
                    } catch (_: IOException) {
                        // A missing image does not prevent the text from being saved.
                    } finally {
                        temp.delete()
                    }
                }
                val updated = snapshot.floors.map { floor ->
                    floor.copy(body = floor.body.map { part ->
                        if (part.image == null) part else part.copy(image = stored[part.image])
                    })
                }.associateBy { it.number }
                val earlier = read(directory)?.floors.orEmpty().filterNot { it.number in updated }
                val record = snapshot.copy(floors = (earlier + updated.values).sortedBy { it.number })
                val index = AtomicFile(File(directory, "thread.json"))
                val bytes = Json.encodeToString(OfflineThread.serializer(), record).encodeToByteArray()
                if (bytes.size.toLong() > budget + index.baseFile.length()) throw IOException("Offline storage is full")
                val output = index.startWrite()
                try {
                    output.write(bytes)
                    index.finishWrite(output)
                } catch (error: Exception) {
                    index.failWrite(output)
                    throw error
                }
                val usedImages = record.floors.flatMap { it.body }.mapNotNull { it.image }.toSet()
                directory.listFiles().orEmpty()
                    .filter { it.name.startsWith("image-") && it.name !in usedImages }
                    .forEach { it.delete() }
                urls.size - stored.size
            } catch (error: Exception) {
                added.forEach { it.delete() }
                throw error
            }
        }
    }
}
