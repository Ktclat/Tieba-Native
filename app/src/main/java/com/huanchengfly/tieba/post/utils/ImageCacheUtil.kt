package com.huanchengfly.tieba.post.utils

import android.content.Context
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

    enum class Part(val title: String) {
        Downloads("下载图片"), Rendered("处理后的图片"), Temporary("临时分享和旧版缓存")
    }

    suspend fun clear(context: Context, parts: Set<Part>) {
        withContext(Dispatchers.Main.immediate) {
            context.sketch.memoryCache.clear()
            context.sketch.bitmapPool.clear()
        }
        withContext(Dispatchers.IO) {
            if (Part.Downloads in parts) context.sketch.downloadCache.clear()
            if (Part.Rendered in parts) context.sketch.resultCache.clear()
            if (Part.Temporary in parts) directories(context).forEach { check(it.deleteRecursively()) }
        }
    }

    suspend fun sizes(context: Context) = withContext(Dispatchers.IO) {
        val files = directories(context).sumOf { root -> root.walkTopDown().filter { it.isFile }.sumOf { it.length() } }
        mapOf(Part.Downloads to context.sketch.downloadCache.size,
            Part.Rendered to context.sketch.resultCache.size, Part.Temporary to files)
    }
}
