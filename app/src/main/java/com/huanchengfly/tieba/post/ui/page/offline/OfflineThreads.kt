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
internal data class OfflineReply(val author: String, val body: String, val images: List<String> = emptyList())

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
    val checksums: Map<String, Long> = emptyMap(),
)

internal object OfflineThreads {
    private fun OfflineFloor.images() = body.mapNotNull { it.image } + replies.flatMap { it.images }
    val limits = listOf(48, 96, 256, 512, 1024)
    private fun preferences(context: Context) = context.getSharedPreferences("offline_limits", Context.MODE_PRIVATE)
    fun limit(context: Context, account: String?) = preferences(context).getInt(account ?: "guest", 96)
    fun setLimit(context: Context, account: String?, mb: Int) {
        require(mb in limits)
        preferences(context).edit().putInt(account ?: "guest", mb).apply()
    }
    suspend fun usage(context: Context, account: String?) = withContext(Dispatchers.IO) {
        root(context, account).walkTopDown().filter(File::isFile).sumOf(File::length)
    }
    suspend fun clear(context: Context, account: String?) = withContext(Dispatchers.IO) {
        writer.withLock { root(context, account).deleteRecursively() }
    }

    private fun checksum(file: File): Long {
        val crc = java.util.zip.CRC32()
        file.inputStream().buffered().use { input ->
            val buffer = ByteArray(32768)
            while (true) {
                val n = input.read(buffer)
                if (n < 0) break
                crc.update(buffer, 0, n)
            }
        }
        return crc.value
    }

    suspend fun verify(context: Context, account: String?): Int = withContext(Dispatchers.IO) {
        writer.withLock {
            root(context, account).listFiles().orEmpty().filter { it.isDirectory }.sumOf { dir ->
                val thread = read(dir) ?: return@sumOf 1
                thread.floors.flatMap { it.images() }.distinct().count { name ->
                    val file = File(dir, name)
                    !valid(file) || thread.checksums[name]?.let { expected ->
                        runCatching { checksum(file) }.getOrNull() != expected
                    } == true
                }
            }
        }
    }

    private fun valid(file: File): Boolean {
        if (!file.isFile || file.length() !in 1..IMAGE_BYTES) return false
        val bounds = android.graphics.BitmapFactory.Options().apply { inJustDecodeBounds = true }
        android.graphics.BitmapFactory.decodeFile(file.path, bounds)
        return bounds.outWidth > 0 && bounds.outHeight > 0 && bounds.outMimeType?.startsWith("image/") == true
    }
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
            val directory = directory(context, account, snapshot.id).apply { mkdirs() }
            val previous = read(directory)
            val remaining = limit(context, account) * 1024L * 1024 - usage(context, account)
            var budget = remaining
            val added = mutableListOf<File>()
            val urls = snapshot.floors.flatMap { it.images() }.distinct()
            val stored = mutableMapOf<String, String>()
            try {
                for (url in urls) {
                    if (Uri.parse(url).scheme !in setOf("http", "https")) continue
                    val name = "image-${url.toMD5()}"
                    val file = File(directory, name)
                    if (valid(file) && previous?.checksums?.get(name)?.let { it == checksum(file) } != false) {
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
                        if (valid(temp) && temp.renameTo(file)) {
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
                    }, replies = floor.replies.map { reply ->
                        reply.copy(images = reply.images.mapNotNull(stored::get))
                    })
                }.associateBy { it.number }
                val earlier = previous?.floors.orEmpty().filterNot { it.number in updated }
                val floors = (earlier + updated.values).sortedBy { it.number }
                val usedImages = floors.flatMap { it.images() }.toSet()
                val checksums = previous?.checksums.orEmpty().filterKeys { it in usedImages }.toMutableMap()
                for (name in stored.values) checksums[name] = checksum(File(directory, name))
                val record = snapshot.copy(floors = floors, checksums = checksums)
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
