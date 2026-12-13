package com.huanchengfly.tieba.post.services

import android.Manifest
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationChannelCompat
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.app.ServiceCompat
import com.huanchengfly.tieba.post.R
import com.huanchengfly.tieba.post.utils.AppIconUtil
import com.huanchengfly.tieba.post.api.retrofit.exception.getErrorMessage
import com.huanchengfly.tieba.post.pendingIntentFlagImmutable
import com.huanchengfly.tieba.post.utils.AccountUtil
import com.huanchengfly.tieba.post.utils.ForumSignProgress
import com.huanchengfly.tieba.post.utils.ForumSignStatus
import com.huanchengfly.tieba.post.utils.SingleAccountSigner
import com.huanchengfly.tieba.post.utils.appPreferences
import java.util.Calendar
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class OKSignService : Service() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var task: Job? = null
    private val notifications by lazy { NotificationManagerCompat.from(this) }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action != ACTION_START_SIGN) {
            stopSelf(startId)
            return START_NOT_STICKY
        }
        if (task?.isActive == true) return START_NOT_STICKY

        val account = AccountUtil.getLoginInfo()
        var state = ForumSignProgress(account?.uid)
        notifications.createNotificationChannel(
            NotificationChannelCompat.Builder(CHANNEL, NotificationManagerCompat.IMPORTANCE_LOW)
                .setName(getString(R.string.title_oksign)).setShowBadge(false).build(),
        )
        startForeground(NOTIFICATION_ID, notification(state).build())
        ForumSignStatus.publish(state)
        task = scope.launch {
            try {
                state = if (account == null || intent.getStringExtra(ACCOUNT_ID) != account.uid) {
                    state.copy(running = false, error = getString(R.string.text_login_first))
                } else {
                    withContext(Dispatchers.IO) {
                        SingleAccountSigner(this@OKSignService, account).run { update ->
                            state = update
                            publish(update)
                        }
                    }
                }
                if (state.error == null && state.signed == state.total && AccountUtil.getLoginInfo()?.uid == account?.uid) {
                    appPreferences.signDay = Calendar.getInstance()[Calendar.DAY_OF_MONTH]
                }
                publish(state)
            } catch (cancelled: CancellationException) {
                publish(state.copy(running = false, error = getString(R.string.sign_interrupted)))
                throw cancelled
            } catch (failure: Exception) {
                publish(state.copy(running = false, error = failure.getErrorMessage()))
            } finally {
                ServiceCompat.stopForeground(this@OKSignService, ServiceCompat.STOP_FOREGROUND_DETACH)
                stopSelf()
            }
        }
        return START_NOT_STICKY
    }

    private fun publish(state: ForumSignProgress) {
        ForumSignStatus.publish(state)
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
            checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED
        ) notifications.notify(NOTIFICATION_ID, notification(state).build())
    }

    private fun notification(state: ForumSignProgress): NotificationCompat.Builder {
        val text = signProgressText(state)
        val launch = packageManager.getLaunchIntentForPackage(packageName)
        return NotificationCompat.Builder(this, CHANNEL)
            .also { AppIconUtil.notificationBranding(this, it) }
            .setForegroundServiceBehavior(NotificationCompat.FOREGROUND_SERVICE_IMMEDIATE)
            .setContentTitle(getString(if (state.running) R.string.title_oksign else R.string.title_oksign_finish))
            .setContentText(text)
            .setStyle(NotificationCompat.BigTextStyle().bigText(text))
            .setOngoing(state.running)
            .setAutoCancel(!state.running)
            .apply {
                if (state.running) setProgress(state.total ?: 0, state.processed, state.total == null)
                if (launch != null) setContentIntent(
                    PendingIntent.getActivity(this@OKSignService, 0, launch, pendingIntentFlagImmutable()),
                )
            }
    }

    override fun onDestroy() {
        scope.cancel()
        super.onDestroy()
    }

    companion object {
        private const val CHANNEL = "1"
        private const val NOTIFICATION_ID = 1
        private const val ACCOUNT_ID = "accountId"

        internal fun startIntent(context: Context, accountId: String): Intent =
            Intent(context, OKSignService::class.java)
                .setAction(ACTION_START_SIGN)
                .putExtra(ACCOUNT_ID, accountId)
        const val ACTION_START_SIGN = "com.huanchengfly.tieba.post.service.action.ACTION_SIGN_START"
    }
}

internal fun Context.signProgressText(state: ForumSignProgress): String = when {
    state.error != null -> state.error
    state.running && state.total == null -> getString(R.string.sign_loading_forums)
    state.running -> getString(R.string.sign_progress_count, state.processed, state.total ?: 0) +
        state.forumName.takeIf { it.isNotBlank() }?.let { "\n$it" }.orEmpty()
    state.total == 0 -> getString(R.string.text_oksign_no_signable)
    else -> getString(R.string.sign_result_count, state.signed, (state.total ?: 0) - state.signed)
}
