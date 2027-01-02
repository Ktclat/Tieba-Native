package com.huanchengfly.tieba.post.api.retrofit.interfaces

import com.google.gson.annotations.SerializedName
import kotlinx.coroutines.flow.Flow
import retrofit2.http.FieldMap
import retrofit2.http.FormUrlEncoded
import retrofit2.http.Header
import retrofit2.http.POST

internal interface CloudApi {
    @POST("/c/c/excellent/submitCancelDislike")
    @FormUrlEncoded
    fun unblockForum(@Header("Cookie") cookie: String, @FieldMap form: Map<String, String>): Flow<CloudResult>

    @POST("/c/c/excellent/submitDislike")
    @FormUrlEncoded
    fun blockForum(@Header("Cookie") cookie: String, @FieldMap form: Map<String, String>): Flow<CloudResult>

    @POST("/c/c/thread/setPrivacy")
    @FormUrlEncoded
    fun threadPrivacy(@Header("Cookie") cookie: String, @FieldMap form: Map<String, String>): Flow<CloudResult>
}

@androidx.annotation.Keep
internal data class CloudResult(
    @SerializedName("error_code", alternate = ["errno", "no"])
    val errorCode: Int? = null,
)
