package com.huanchengfly.tieba.post.api.retrofit.interceptors

import com.huanchengfly.tieba.post.api.models.CommonResponse
import com.huanchengfly.tieba.post.api.models.protos.Error as ServerError
import com.squareup.wire.ProtoReader
import okio.BufferedSource
import com.huanchengfly.tieba.post.api.retrofit.exception.TiebaApiException
import okhttp3.Interceptor
import okhttp3.Response

object ProtoFailureResponseInterceptor : Interceptor {
    override fun intercept(chain: Interceptor.Chain): Response {
        val response = chain.proceed(chain.request())
        val body = response.body
        if (!response.isSuccessful || body == null || body.contentLength() == 0L) return response

        val error = try {
            body.source().peek().use { readServerError(it) }
        } catch (_: Exception) {
            // Let the endpoint-specific converter report malformed or non-standard bodies.
            return response
        }
        if (error != null && error.error_code != 0) {
            response.close()
            throw TiebaApiException(CommonResponse(error.error_code, error.error_msg))
        }
        return response
    }
}

// Skip payload fields rather than retaining the entire response as unknown Wire fields.
internal fun readServerError(source: BufferedSource): ServerError? {
    val reader = ProtoReader(source)
    reader.beginMessage()
    while (true) {
        when (reader.nextTag()) {
            -1 -> return null
            1 -> return ServerError.ADAPTER.decode(reader)
            else -> reader.skip()
        }
    }
}
