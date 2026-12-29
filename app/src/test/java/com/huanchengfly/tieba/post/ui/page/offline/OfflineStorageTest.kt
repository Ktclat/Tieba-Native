package com.huanchengfly.tieba.post.ui.page.offline

import android.app.Application
import android.graphics.Bitmap
import android.net.Uri
import com.huanchengfly.tieba.post.App
import com.huanchengfly.tieba.post.toMD5
import com.huanchengfly.tieba.post.ui.AppContextRule
import com.huanchengfly.tieba.post.ui.page.settings.backup.BackupSection
import com.huanchengfly.tieba.post.ui.page.settings.backup.LocalBackup
import com.huanchengfly.tieba.post.ui.page.settings.backup.sections
import com.huanchengfly.tieba.post.utils.HistoryUtil
import com.huanchengfly.tieba.post.models.database.History
import java.io.File
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.litepal.LitePal
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [28], application = Application::class)
@org.robolectric.annotation.GraphicsMode(org.robolectric.annotation.GraphicsMode.Mode.NATIVE)
class OfflineStorageTest {
    @get:Rule val app = AppContextRule()

    @Test(timeout = 15000) fun nestedImagesRetainedCheckedAndClearedForOneOwner() = runBlocking {
        val context = App.INSTANCE
        val url = "https://example.org/test.png"
        val name = "image-${url.toMD5()}"
        val file = File(OfflineThreads.image(context, "42", 10, name).path!!)
        file.parentFile!!.mkdirs()
        file.outputStream().use {
            Bitmap.createBitmap(3, 4, Bitmap.Config.ARGB_8888).compress(Bitmap.CompressFormat.PNG, 100, it)
        }
        val floor = OfflineFloor(2, "楼层", emptyList(), listOf(OfflineReply("回复", "图片", listOf(url))))
        val thread = OfflineThread(10, "帖子", "测试", 1, listOf(floor))
        assertEquals(0, OfflineThreads.save(context, "42", thread))
        val saved = OfflineThreads.get(context, "42", 10)!!
        assertEquals(listOf(name), saved.floors.single().replies.single().images)
        assertEquals(0, OfflineThreads.verify(context, "42"))
        assertNull(OfflineThreads.get(context, "43", 10))
        OfflineThreads.setLimit(context, "42", 256)
        assertEquals(96, OfflineThreads.limit(context, "43"))
        file.appendBytes(byteArrayOf(0))
        assertEquals(1, OfflineThreads.verify(context, "42"))
        OfflineThreads.clear(context, "43")
        assertTrue(file.exists())
        OfflineThreads.clear(context, "42")
        assertEquals(0L, OfflineThreads.usage(context, "42"))
    }

    @Test fun uncheckedHistoryNeverEntersBackup() = runBlocking {
        val context = App.INSTANCE
        LitePal.initialize(context)
        LitePal.deleteAll(com.huanchengfly.tieba.post.models.database.Account::class.java)
        com.huanchengfly.tieba.post.utils.AccountUtil.init(context)
        HistoryUtil.deleteAll()
        HistoryUtil.saveHistory(History("隐藏内容", "99", HistoryUtil.TYPE_THREAD), async = false)
        val file = File(context.cacheDir, "selected.json")
        LocalBackup.export(context, Uri.fromFile(file), null, setOf(BackupSection.Filters))
        assertFalse(file.readText().contains("隐藏内容"))
        LocalBackup.export(context, Uri.fromFile(file), null, setOf(BackupSection.History))
        val result = LocalBackup.read(context, Uri.fromFile(file))
        assertEquals(setOf(BackupSection.History), result.sections())
        assertTrue(result.visits.any { it.title == "隐藏内容" })
    }
}
