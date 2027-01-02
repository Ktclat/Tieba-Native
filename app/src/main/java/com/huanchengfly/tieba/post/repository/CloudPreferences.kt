package com.huanchengfly.tieba.post.repository

import com.huanchengfly.tieba.post.api.ClientVersion
import com.huanchengfly.tieba.post.api.buildCommonRequest
import com.huanchengfly.tieba.post.api.buildProtobufRequestBody
import com.huanchengfly.tieba.post.api.models.protos.CloudForumPage
import com.huanchengfly.tieba.post.api.models.protos.CloudForumQuery
import com.huanchengfly.tieba.post.api.models.protos.CloudForumRequest
import com.huanchengfly.tieba.post.api.retrofit.RetrofitTiebaApi
import com.huanchengfly.tieba.post.utils.AccountUtil
import com.huanchengfly.tieba.post.toMD5
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext

internal sealed class CloudChange(val label: String) {
    class Forum(val id: Long, val name: String, val block: Boolean) :
        CloudChange(if (block) "从首页推荐屏蔽「$name」吧" else "解除「$name」吧的推荐屏蔽")
    class Privacy(val fid: Long, val tid: Long, val pid: Long, val hide: Boolean) :
        CloudChange(if (hide) "在个人主页隐藏此帖" else "在个人主页公开此帖")
}

internal fun forumFeedback(id: Long, now: Long): String {
    require(id > 0)
    return """[{"tid":1,"dislike_ids":7,"fid":$id,"click_time":$now}]"""
}

// These endpoints use the web form protocol, without Android client parameters.
internal fun CloudChange.form(now: Long): Map<String, String> {
    val fields = when (this) {
        is CloudChange.Forum -> {
            require(id > 0)
            if (block) mapOf("dislike" to forumFeedback(id, now), "dislike_from" to "homepage")
            else mapOf("cuid" to "-", "forum_id" to id.toString())
        }
        is CloudChange.Privacy -> {
            require(fid > 0 && tid > 0 && pid > 0)
            mapOf("forum_id" to fid.toString(), "is_hide" to if (hide) "1" else "0",
                "post_id" to pid.toString(), "thread_id" to tid.toString())
        }
    } + ("_client_type" to "20")
    val raw = fields.toSortedMap().entries.joinToString("") { "${it.key}=${it.value}" }
    return fields + ("sign" to (raw + "36770b1f34c9bbf2e7d1a99d2b82fa9e").toMD5().lowercase())
}

internal suspend fun CloudChange.submit(owner: String) = withContext(Dispatchers.IO) {
    val account = checkNotNull(AccountUtil.currentAccount)
    check(owner.isNotBlank() && account.uid == owner && account.bduss.isNotBlank())
    val cookie = "BDUSS=${account.bduss}"
    val api = RetrofitTiebaApi.cloudApi
    val fields = form(System.currentTimeMillis())
    val result = when (this@submit) {
        is CloudChange.Forum -> if (block) api.blockForum(cookie, fields) else api.unblockForum(cookie, fields)
        is CloudChange.Privacy -> api.threadPrivacy(cookie, fields)
    }.first()
    check(result.errorCode == 0 && AccountUtil.currentAccount?.uid == owner)
}

internal suspend fun cloudForums(owner: String, page: Int): CloudForumPage = withContext(Dispatchers.IO) {
    check(AccountUtil.currentAccount?.uid == owner)
    val version = ClientVersion.TIEBA_V12
    val query = CloudForumQuery(common = buildCommonRequest(clientVersion = version), pn = page, rn = 30)
    val request = buildProtobufRequestBody(CloudForumRequest(query), version)
    val response = RetrofitTiebaApi.OFFICIAL_PROTOBUF_TIEBA_V12_API.cloudForums(request).first()
    check((response.error?.error_code ?: 0) == 0)
    checkNotNull(response.data_)
}
