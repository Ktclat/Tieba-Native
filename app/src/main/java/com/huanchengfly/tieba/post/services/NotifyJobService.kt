package com.huanchengfly.tieba.post.services

import com.huanchengfly.tieba.post.utils.JobServiceUtil
import android.os.PersistableBundle
import android.content.ComponentName
import android.app.job.JobScheduler
import android.app.job.JobInfo
import android.app.NotificationChannel
import android.app.NotificationChannelGroup
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.job.JobParameters
import android.app.job.JobService
import android.content.Context
import android.content.Intent
import android.content.Intent.ACTION_VIEW
import android.net.Uri
import android.os.Build
import com.huanchengfly.tieba.post.MainActivityV2
import com.huanchengfly.tieba.post.dataStore
import com.huanchengfly.tieba.post.ui.page.threadstore.favoriteRows
import com.huanchengfly.tieba.post.ui.page.threadstore.hasTrackedUpdate
import com.huanchengfly.tieba.post.ui.page.threadstore.FavoriteReadingPosition
import com.huanchengfly.tieba.post.utils.HistoryUtil
import com.huanchengfly.tieba.post.utils.RecordBrowsingHistoryKey
import androidx.datastore.preferences.core.booleanPreferencesKey
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.first
import retrofit2.awaitResponse
import androidx.core.app.NotificationCompat
import com.huanchengfly.tieba.post.R
import com.huanchengfly.tieba.post.utils.AppIconUtil
import com.huanchengfly.tieba.post.utils.AccountUtil
import com.huanchengfly.tieba.post.api.TiebaApi
import com.huanchengfly.tieba.post.api.models.MsgBean
import com.huanchengfly.tieba.post.pendingIntentFlagImmutable
import com.huanchengfly.tieba.post.ui.common.theme.utils.ThemeUtils

class NotifyJobService : JobService() {
    var notificationManager: NotificationManager? = null
    private fun createChannel(id: String, name: String) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                id,
                name, NotificationManager.IMPORTANCE_DEFAULT
            )
            channel.group = CHANNEL_GROUP
            channel.setShowBadge(true)
            notificationManager!!.createNotificationChannel(channel)
        }
    }

    private var work: Job? = null

    override fun onStartJob(params: JobParameters): Boolean {
        val owner = AccountUtil.currentAccount?.uid ?: return false
        if (params.extras.getString(ACCOUNT)?.let { it != owner } == true) return false
        notificationManager = getSystemService(NotificationManager::class.java) ?: return false
        work?.cancel()
        work = CoroutineScope(Dispatchers.Main).launch {
            var retry = false
            try {
                notificationManager?.createNotificationChannelGroup(NotificationChannelGroup(CHANNEL_GROUP, CHANNEL_GROUP_NAME))
                createChannel(CHANNEL_REPLY, CHANNEL_REPLY_NAME)
                createChannel(CHANNEL_AT, CHANNEL_AT_NAME)
                try {
                    val message = TiebaApi.getInstance().msg().awaitResponse().body()
                    if (owner != AccountUtil.currentAccount?.uid) return@launch
                    if (message != null) publishMessages(message)
                } catch (e: CancellationException) { throw e }
                catch (_: Exception) { retry = true }
                if (owner == AccountUtil.currentAccount?.uid) checkTrackedFavorites(owner)
            } catch (e: CancellationException) { throw e }
            catch (_: Exception) { /* Keep the next scheduled check. */ }
            finally {
                if (isActive) jobFinished(params, retry && owner == AccountUtil.currentAccount?.uid)
            }
        }
        return true
    }

    private fun publishMessages(msg: MsgBean) {
        fun broadcast(channel: String, count: Int) {
            sendBroadcast(Intent(ACTION_NEW_MESSAGE).setPackage(packageName)
                .putExtra("channel", channel).putExtra("count", count))
        }
        val replies = msg.message?.replyMe?.toIntOrNull()?.coerceAtLeast(0) ?: 0
        val mentions = msg.message?.atMe?.toIntOrNull()?.coerceAtLeast(0) ?: 0
        broadcast(CHANNEL_TOTAL, replies + mentions)
        if (replies > 0) {
            broadcast(CHANNEL_REPLY, replies)
            updateNotification(getString(R.string.tips_message_reply, replies.toString()), ID_REPLY,
                CHANNEL_REPLY, CHANNEL_REPLY_NAME, Intent(ACTION_VIEW, Uri.parse("tblite://notifications/0")))
        }
        if (mentions > 0) {
            broadcast(CHANNEL_AT, mentions)
            updateNotification(getString(R.string.tips_message_at, mentions.toString()), ID_AT,
                CHANNEL_AT, CHANNEL_AT_NAME, Intent(ACTION_VIEW, Uri.parse("tblite://notifications/1")))
        }
    }

    private suspend fun checkTrackedFavorites(owner: String) {
        if (notificationManager?.areNotificationsEnabled() != true) return
        val settings = dataStore.data.first()
        if (settings[booleanPreferencesKey("favoriteAlerts")] != true) return
        val tracking = getSharedPreferences("favorite-tracking-$owner", 0)
        val targets = tracking.all.keys.toMutableSet()
        if (targets.isEmpty()) return
        createChannel("favorites", "收藏追更")
        if (notificationManager?.getNotificationChannel("favorites")?.importance == NotificationManager.IMPORTANCE_NONE) return
        val notified = getSharedPreferences("favorite-notified-$owner", 0)
        // Bound each job and continue at the saved offset for large collections.
        var offset = notified.getInt("offset", 0)
        val changes = mutableMapOf<String, Long>()
        for (page in 1..4) {
            if (owner != AccountUtil.currentAccount?.uid) return
            val rows = TiebaApi.getInstance().threadStoreAtOffsetFlow(offset).first().favoriteRows()
            if (rows.isEmpty()) {
                offset = 0
                break
            }
            for (row in rows) {
                if (!targets.remove(row.threadId)) continue
                val mark = maxOf(tracking.getLong(row.threadId, 0), notified.getLong(row.threadId, 0))
                if (!row.hasTrackedUpdate(mark, null)) continue
                val position = if (settings[RecordBrowsingHistoryKey] != false) {
                    FavoriteReadingPosition.fromHistory(HistoryUtil.latestThreadVisit(row.threadId, HistoryUtil.owner(owner))?.extras)
                } else null
                if (row.hasTrackedUpdate(mark, position)) changes[row.threadId] = row.maxPid.toLong()
            }
            offset += rows.size
            if (targets.isEmpty()) {
                offset = 0
                break
            }
        }
        if (owner != AccountUtil.currentAccount?.uid) return
        changes.entries.removeAll { (id, pid) -> !tracking.contains(id) || tracking.getLong(id, 0) >= pid }
        if (changes.isNotEmpty()) {
            updateNotification("${changes.size} 个追更帖有新回复", 22, "favorites", "收藏追更",
                Intent(ACTION_VIEW, Uri.parse("tblite://favorite")))
        }
        notified.edit().apply {
            putInt("offset", offset)
            changes.forEach { (id, pid) -> putLong(id, pid) }
        }.apply()
    }

    override fun onStopJob(params: JobParameters): Boolean {
        work?.cancel()
        work = null
        return true
    }

    override fun onDestroy() {
        work?.cancel()
        super.onDestroy()
    }

    private fun updateNotification(
        text: String,
        id: Int,
        channel: String,
        channelName: String,
        intent: Intent
    ) {
        val notification = NotificationCompat.Builder(this, channel)
            .setSubText(channelName)
            .setContentText(getString(R.string.tip_touch_to_view))
            .setContentTitle(text)
            .also { AppIconUtil.notificationBranding(this, it) }
            .setWhen(System.currentTimeMillis())
            .setAutoCancel(true)
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setContentIntent(
                PendingIntent.getActivity(
                    this,
                    0,
                    intent.setClass(this, MainActivityV2::class.java),
                    pendingIntentFlagImmutable()
                )
            )
            .setColor(ThemeUtils.getColorByAttr(this, R.attr.colorPrimary))
            .build()
        notificationManager!!.notify(id, notification)
    }

    companion object {
        private const val ACCOUNT = "notification_account"
        internal fun updateSchedule(context: Context, accountId: String?) {
            val scheduler = context.getSystemService(JobScheduler::class.java) ?: return
            val id = JobServiceUtil.getJobId(context)
            val pending = scheduler.getPendingJob(id)
            if (accountId == null) {
                if (pending != null) scheduler.cancel(id)
            } else if (pending?.extras?.getString(ACCOUNT) != accountId) {
                val job = JobInfo.Builder(id, ComponentName(context, NotifyJobService::class.java))
                    .setExtras(PersistableBundle().apply { putString(ACCOUNT, accountId) })
                    .setPersisted(true)
                    .setPeriodic(30 * 60 * 1000L)
                    .setRequiredNetworkType(JobInfo.NETWORK_TYPE_ANY)
                    .build()
                scheduler.schedule(job)
            }
        }

        val TAG = NotifyJobService::class.java.simpleName
        const val ACTION_NEW_MESSAGE = "com.huanchengfly.tieba.post.action.NEW_MESSAGE"
        const val CHANNEL_GROUP = "20"
        const val CHANNEL_AT = "3"
        const val CHANNEL_AT_NAME = "提到我的"
        const val CHANNEL_TOTAL = "total"
        const val ID_REPLY = 20
        const val ID_AT = 21
        private const val CHANNEL_GROUP_NAME = "消息通知"
        private const val CHANNEL_REPLY = "2"
        private const val CHANNEL_REPLY_NAME = "回复我的"
    }
}