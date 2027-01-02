package com.huanchengfly.tieba.post.ui.page.thread

import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.widget.Toast
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.IntSize
import androidx.core.content.FileProvider
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import kotlin.math.ceil

// Only allocate a layer on demand. Capture the complete measured comment, not the viewport.
@Composable
internal fun Modifier.captureComment(active: Boolean, background: Color, finished: () -> Unit): Modifier {
    if (!active) return this
    val context = LocalContext.current
    val layer = rememberGraphicsLayer()
    val ready = remember { CompletableDeferred<Unit>() }
    LaunchedEffect(layer) {
        try {
            ready.await()
            val image = layer.toImageBitmap().asAndroidBitmap()
            shareCommentImage(context, image)
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            Toast.makeText(context, "无法分享长图，请稍后重试", Toast.LENGTH_SHORT).show()
        } finally {
            finished()
        }
    }
    return drawWithContent {
        if (!ready.isCompleted && size.width > 0 && size.height > 0) {
            val factor = minOf(1f, 1440f / size.width, 4096f / size.height)
            val pixels = IntSize(ceil(size.width * factor).toInt(), ceil(size.height * factor).toInt())
            layer.record(size = pixels) {
                drawRect(background)
                scale(factor, pivot = Offset.Zero) { this@drawWithContent.drawContent() }
            }
            ready.complete(Unit)
        }
        drawContent()
    }
}

internal suspend fun shareCommentImage(context: Context, bitmap: Bitmap) {
    val uri = withContext(Dispatchers.IO) {
        val directory = File(context.cacheDir, ".shareTemp").apply { mkdirs() }
        directory.listFiles()?.filter {
            it.name.startsWith("reading_") && System.currentTimeMillis() - it.lastModified() > 86_400_000L
        }?.forEach { it.delete() }
        val file = File.createTempFile("reading_", ".png", directory)
        try {
            file.outputStream().use { check(bitmap.compress(Bitmap.CompressFormat.PNG, 100, it)) }
            FileProvider.getUriForFile(context, "${context.packageName}.share.FileProvider", file)
        } catch (e: Exception) {
            file.delete()
            throw e
        }
    }
    val send = Intent(Intent.ACTION_SEND).apply {
        type = "image/png"
        putExtra(Intent.EXTRA_STREAM, uri)
        clipData = ClipData.newRawUri("评论", uri)
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }
    context.startActivity(Intent.createChooser(send, "分享长图"))
}
