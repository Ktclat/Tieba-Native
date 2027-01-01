package com.huanchengfly.tieba.post.utils

import android.content.Context
import android.text.format.Formatter
import com.github.panpf.sketch.sketch
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

object ImageCacheUtil {
    private fun directories(context: Context) = listOfNotNull(
        File(context.cacheDir, "image_manager_disk_cache"),
        context.externalCacheDir?.let { File(it, "image_manager_disk_cache") },
        File(context.cacheDir, ".shareTemp"),
    )

    suspend fun clearImageAllCache(context: Context) {
        withContext(Dispatchers.Main.immediate) {
            context.sketch.memoryCache.clear()
            context.sketch.bitmapPool.clear()
        }
        withContext(Dispatchers.IO) {
            context.sketch.downloadCache.clear()
            context.sketch.resultCache.clear()
            directories(context).forEach { check(it.deleteRecursively()) }
        }
    }

    suspend fun getCacheSize(context: Context) = withContext(Dispatchers.IO) {
        val files = directories(context).sumOf { root -> root.walkTopDown().filter { it.isFile }.sumOf { it.length() } }
        val bytes = context.sketch.run { downloadCache.size + resultCache.size }
        Formatter.formatFileSize(context, files + bytes)
    }
}
