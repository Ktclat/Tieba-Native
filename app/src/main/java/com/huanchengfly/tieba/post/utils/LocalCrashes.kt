package com.huanchengfly.tieba.post.utils

import android.content.Context
import com.huanchengfly.tieba.post.BuildConfig
import java.io.File
import java.util.concurrent.atomic.AtomicBoolean

internal object LocalCrashes {
    private val writing = AtomicBoolean()
    @Volatile private var screens: List<String> = emptyList()

    // Only class names, never routes, arguments, titles, or typed content.
    fun recordScreen(name: String) {
        if (name.isEmpty() || name.length > 100 || !name.all { it.isLetterOrDigit() || it == '_' }) return
        if (screens.lastOrNull() != name) screens = screens.takeLast(4) + name
    }
    fun directory(context: Context) = File(context.noBackupFilesDir, "crashes")

    // Never persist exception messages, URLs, account fields or device identifiers.
    fun report(error: Throwable, sdk: Int, time: Long): String = buildString {
        appendLine("Tieba Native ${BuildConfig.VERSION_NAME} · API $sdk · $time")
        val runtime = Runtime.getRuntime()
        val used = (runtime.totalMemory() - runtime.freeMemory()) / 1048576
        appendLine("Java 堆内存 $used / ${runtime.maxMemory() / 1048576} MB")
        generateSequence(error) { it.cause }.take(5).forEach { cause ->
            appendLine(cause.javaClass.name)
            cause.stackTrace.take(36).forEach {
                appendLine("  ${it.className}.${it.methodName} (${it.fileName}:${it.lineNumber})")
            }
        }
        if (screens.isNotEmpty()) appendLine("最近页面 " + screens.joinToString(" → "))
    }.take(24000)

    fun install(context: Context) {
        val previous = Thread.getDefaultUncaughtExceptionHandler() ?: return
        Thread.setDefaultUncaughtExceptionHandler { thread, error ->
            try {
                if (error !is OutOfMemoryError && writing.compareAndSet(false, true)) {
                    runCatching {
                        val dir = directory(context).apply { mkdirs() }
                        val now = System.currentTimeMillis()
                        File(dir, "$now.txt").writeText(report(error, android.os.Build.VERSION.SDK_INT, now))
                        dir.listFiles()?.sortedByDescending { it.name }?.drop(5)?.forEach { it.delete() }
                    }
                }
            } finally {
                previous.uncaughtException(thread, error)
            }
        }
    }
}
