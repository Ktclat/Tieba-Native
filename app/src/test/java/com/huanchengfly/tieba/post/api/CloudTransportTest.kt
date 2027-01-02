package com.huanchengfly.tieba.post.api

import com.huanchengfly.tieba.post.api.retrofit.adapter.FlowCallAdapterFactory
import com.huanchengfly.tieba.post.api.retrofit.converter.gson.GsonConverterFactory
import com.huanchengfly.tieba.post.api.retrofit.exception.TiebaApiException
import com.huanchengfly.tieba.post.api.retrofit.interceptors.FailureResponseInterceptor
import com.huanchengfly.tieba.post.api.retrofit.interfaces.CloudApi
import com.huanchengfly.tieba.post.repository.CloudChange
import com.huanchengfly.tieba.post.repository.form
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import okhttp3.FormBody
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Request
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.*
import org.junit.Test
import retrofit2.Retrofit

class CloudTransportTest {
    @Test fun unblockPostsTheExpectedFormAndSurfacesServerErrors() = runBlocking {
        var result = """{"error_code":"0"}"""
        lateinit var captured: Request
        val client = OkHttpClient.Builder().addInterceptor(FailureResponseInterceptor)
            .addInterceptor { chain ->
                captured = chain.request()
                Response.Builder().request(captured).protocol(Protocol.HTTP_1_1)
                    .code(200).message("fixture").body(result.toResponseBody()).build()
            }.build()
        val api = Retrofit.Builder().baseUrl("https://example.invalid/").client(client)
            .addCallAdapterFactory(FlowCallAdapterFactory.create())
            .addConverterFactory(GsonConverterFactory.create()).build().create(CloudApi::class.java)
        val fields = CloudChange.Forum(42, "测试", false).form(1)
        suspend fun unblock() = api.unblockForum("BDUSS=fixture", fields).first()
        assertEquals(0, unblock().errorCode)
        assertEquals("/c/c/excellent/submitCancelDislike", captured.url.encodedPath)
        assertEquals("BDUSS=fixture", captured.header("Cookie"))
        val body = captured.body as FormBody
        assertEquals(fields, (0 until body.size).associate { body.name(it) to body.value(it) })
        result = "{}"
        assertNull(unblock().errorCode)
        result = """{"error_code":123,"error_msg":"fixture"}"""
        try {
            unblock()
            fail("A rejected change must not be reported as successful")
        } catch (e: TiebaApiException) {
            assertEquals(123, e.code)
        }
    }
}
