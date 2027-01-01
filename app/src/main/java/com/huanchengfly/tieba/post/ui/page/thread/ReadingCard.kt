package com.huanchengfly.tieba.post.ui.page.thread

import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.text.StaticLayout
import android.text.TextPaint
import android.text.TextUtils
import android.widget.Toast
import androidx.core.content.FileProvider
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

internal suspend fun shareReadingCard(
    context: Context, heading: String, body: String, background: Int, foreground: Int,
) {
    try {
        val uri = withContext(Dispatchers.IO) {
            val directory = File(context.cacheDir, ".shareTemp").apply { mkdirs() }
            directory.listFiles()?.filter {
                it.name.startsWith("reading_") && System.currentTimeMillis() - it.lastModified() > 86_400_000L
            }?.forEach { it.delete() }
            fun layout(text: String, size: Float, lines: Int): StaticLayout {
                val paint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = foreground
                    textSize = size
                    isFakeBoldText = size > 36f
                }
                return StaticLayout.Builder.obtain(text, 0, text.length, paint, 792)
                    .setLineSpacing(10f, 1f).setMaxLines(lines)
                    .setEllipsize(TextUtils.TruncateAt.END).build()
            }
            val title = layout(heading.take(240), 42f, 4)
            val content = layout(if (body.length > 5000) body.take(4999) + "…" else body, 34f, 90)
            val height = title.height + content.height + 144
            require(height in 1..6500)
            val bitmap = Bitmap.createBitmap(900, height, Bitmap.Config.RGB_565)
            try {
                val canvas = Canvas(bitmap)
                canvas.drawColor(background)
                canvas.translate(54f, 54f)
                title.draw(canvas)
                canvas.translate(0f, title.height + 36f)
                content.draw(canvas)
                val file = File.createTempFile("reading_", ".png", directory)
                file.outputStream().use { check(bitmap.compress(Bitmap.CompressFormat.PNG, 100, it)) }
                FileProvider.getUriForFile(context, "${context.packageName}.share.FileProvider", file)
            } finally {
                bitmap.recycle()
            }
        }
        val send = Intent(Intent.ACTION_SEND).apply {
            type = "image/png"
            putExtra(Intent.EXTRA_STREAM, uri)
            clipData = ClipData.newRawUri("帖子", uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(send, "分享文字长图"))
    } catch (e: CancellationException) {
        throw e
    } catch (_: Exception) {
        Toast.makeText(context, "无法分享长图，请稍后重试", Toast.LENGTH_SHORT).show()
    }
}
