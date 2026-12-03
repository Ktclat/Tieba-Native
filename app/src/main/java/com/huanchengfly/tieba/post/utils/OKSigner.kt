package com.huanchengfly.tieba.post.utils

import android.content.Context
import com.huanchengfly.tieba.post.api.TiebaApi
import com.huanchengfly.tieba.post.models.database.Account
import java.util.concurrent.ThreadLocalRandom
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first

internal class SingleAccountSigner(private val context: Context, private val account: Account) {
    private val api = TiebaApi.getInstance()

    suspend fun run(onProgress: (ForumSignProgress) -> Unit): ForumSignProgress {
        val uid = account.uid
        val verified = AccountUtil.fetchAccountFlow(account).first()
        ensureAccount()
        val server = ForumSignStatus.fetchServerStatus(context, uid)
        ensureAccount()
        val follows = try {
            api.forumRecommendNewFlow().first().data_?.like_forum?.map {
                SignableForum(it.forum_id.toString(), it.forum_name, it.level_id, it.is_sign == 1)
            } ?: error("未收到关注贴吧列表")
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            ensureAccount()
            api.forumRecommendFlow().first().likeForum.orEmpty().map {
                SignableForum(it.forumId, it.forumName, it.levelId.toIntOrNull() ?: 0, it.isSign == "1")
            }
        }
        ensureAccount()
        val recorded = ForumSignStatus.signedForums(context, uid).first()
        ForumSignStatus.confirm(context, uid, follows.filter { it.signed }.map { it.id }.toSet())
        val pending = follows.filter { !it.signed && it.id.toLongOrNull()?.let { id -> id > 0L } == true && it.id !in recorded }
            .distinctBy { it.id }
        var progress = ForumSignProgress(uid, total = pending.size)
        onProgress(progress)
        val eligibleLevel = server?.level?.toIntOrNull()
        val batchLimit = server?.msignStepNum?.toIntOrNull() ?: 0
        val batch = if (context.appPreferences.oksignUseOfficialOksign && eligibleLevel != null && batchLimit > 0) {
            pending.filter { it.level >= eligibleLevel }.take(batchLimit)
        } else emptyList()

        val batchSigned = if (batch.isEmpty()) emptySet() else {
            try {
                ensureAccount()
                val result = api.mSign(batch.joinToString(",") { it.id }, verified.tbs).first()
                val eligibleIds = batch.mapTo(hashSetOf()) { it.id }
                result.info.orEmpty().filter { it.signed == "1" && it.forumId in eligibleIds }.map { it.forumId }.toSet()
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                emptySet()
            }
        }
        ensureAccount()
        ForumSignStatus.confirm(context, uid, batchSigned)
        progress = progress.copy(processed = batchSigned.size, signed = batchSigned.size)
        onProgress(progress)

        val remaining = pending.filterNot { it.id in batchSigned }
        val failures = mutableSetOf<String>()
        remaining.forEachIndexed { index, forum ->
            ensureAccount()
            onProgress(progress.copy(forumName = forum.name))
            val signed = try {
                val response = api.signFlow(forum.id, forum.name, verified.tbs).first()
                response.userInfo?.isSignIn == "1" || response.errorCode == "0"
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                false
            }
            ensureAccount()
            if (signed) ForumSignStatus.confirm(context, uid, setOf(forum.id)) else failures += forum.id
            progress = progress.copy(processed = progress.processed + 1, signed = progress.signed + if (signed) 1 else 0)
            onProgress(progress)
            if (index < remaining.lastIndex) delay(
                if (context.appPreferences.oksignSlowMode) ThreadLocalRandom.current().nextLong(3500, 8000) else 2000,
            )
        }
        if (failures.isNotEmpty()) {
            ForumSignStatus.fetchServerStatus(context, uid)
            val confirmed = ForumSignStatus.signedForums(context, uid).first()
            progress = progress.copy(signed = progress.signed + failures.count { it in confirmed })
        }
        return progress.copy(running = false)
    }

    private fun ensureAccount() {
        if (AccountUtil.getLoginInfo()?.uid != account.uid) throw CancellationException("签到账号已切换")
    }

    private data class SignableForum(val id: String, val name: String, val level: Int, val signed: Boolean)
}
