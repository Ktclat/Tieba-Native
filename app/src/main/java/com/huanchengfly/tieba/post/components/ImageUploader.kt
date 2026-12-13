package com.huanchengfly.tieba.post.components

import android.graphics.BitmapFactory
import android.net.Uri
import com.huanchengfly.tieba.post.App
import com.huanchengfly.tieba.post.api.BOUNDARY
import com.huanchengfly.tieba.post.api.booleanToString
import com.huanchengfly.tieba.post.api.models.UploadPictureResultBean
import com.huanchengfly.tieba.post.api.retrofit.RetrofitTiebaApi
import com.huanchengfly.tieba.post.api.retrofit.body.MyMultipartBody
import com.huanchengfly.tieba.post.api.retrofit.body.buildMultipartBody
import com.huanchengfly.tieba.post.api.retrofit.exception.TiebaException
import com.huanchengfly.tieba.post.api.retrofit.exception.getErrorCode
import com.huanchengfly.tieba.post.api.retrofit.exception.getErrorMessage
import com.huanchengfly.tieba.post.utils.ImageUtil
import com.huanchengfly.tieba.post.utils.MD5Util
import com.huanchengfly.tieba.post.utils.appPreferences
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.asFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flatMapConcat
import kotlinx.coroutines.flow.last
import kotlinx.coroutines.withContext
import okhttp3.RequestBody.Companion.toRequestBody
import java.io.File
import java.io.RandomAccessFile

class ImageUploader(
    private val forumName: String,
    private val chunkSize: Int = DEFAULT_CHUNK_SIZE
) {
    companion object {
        const val DEFAULT_CHUNK_SIZE = 512000

        const val IMAGE_MAX_SIZE = 5242880
        const val ORIGIN_IMAGE_MAX_SIZE = 10485760

        const val PIC_WATER_TYPE_NO = "0"
        const val PIC_WATER_TYPE_USER_NAME = "1"
        const val PIC_WATER_TYPE_FORUM_NAME = "2"
    }

    suspend fun uploadImage(uri: Uri, original: Boolean): UploadPictureResultBean = withContext(Dispatchers.IO) {
        withUploadFile(uri, original) { file ->
            val size = dimensions(file)
            uploadPrepared(file, original, size.outWidth, size.outHeight)
        }
    }

    // Photo Picker and cloud providers grant access to the content URI, not a filesystem path.
    internal suspend fun <T> withUploadFile(uri: Uri, original: Boolean, send: suspend (File) -> T): T {
        val file = File.createTempFile("post-", ".image", App.INSTANCE.cacheDir)
        try {
            val stream = App.INSTANCE.contentResolver.openInputStream(uri) ?: error("无法读取所选图片")
            stream.use { input -> file.outputStream().use { input.copyTo(it) } }
            val limit = if (original) ORIGIN_IMAGE_MAX_SIZE else IMAGE_MAX_SIZE
            if (!original || file.length() > limit) {
                val options = dimensions(file)
                options.inJustDecodeBounds = false
                val longest = maxOf(options.outWidth, options.outHeight)
                while (longest / options.inSampleSize > 3072) options.inSampleSize *= 2
                while (true) {
                    val bitmap = BitmapFactory.decodeFile(file.path, options) ?: error("无法解码所选图片")
                    val bytes = try { ImageUtil.compressImage(bitmap, quality = 95) } finally { bitmap.recycle() }
                    if (bytes.size <= limit) {
                        file.writeBytes(bytes)
                        break
                    }
                    options.inSampleSize *= 2
                }
            }
            return send(file)
        } finally {
            file.delete()
        }
    }

    private fun dimensions(file: File) = BitmapFactory.Options().apply {
        inJustDecodeBounds = true
        inSampleSize = 1
        BitmapFactory.decodeFile(file.path, this)
        check(outWidth > 0 && outHeight > 0) { "图片宽高不正确" }
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    private suspend fun uploadPrepared(
        file: File,
        isOriginImage: Boolean,
        width: Int,
        height: Int,
    ): UploadPictureResultBean {
        val fileLength = file.length()
        val maxSize = if (isOriginImage) ORIGIN_IMAGE_MAX_SIZE else IMAGE_MAX_SIZE
        check(fileLength <= maxSize) { "图片大小超过限制" }
        val fileMd5 = MD5Util.toMd5(file)
        val isMultipleChunkSize = fileLength % chunkSize == 0L
        val totalChunkNum = fileLength / chunkSize + if (isMultipleChunkSize) 0 else 1
        val picWatermarkType =
            App.INSTANCE.appPreferences.picWatermarkType ?: PIC_WATER_TYPE_FORUM_NAME
        return (0 until totalChunkNum).asFlow().flatMapConcat { chunk ->
            val isFinish = chunk == totalChunkNum - 1
            val curChunkSize = if (isFinish) {
                if (isMultipleChunkSize) {
                    chunkSize
                } else {
                    fileLength % chunkSize
                }
            } else {
                chunkSize
            }.toInt()
            val chunkBytes = ByteArray(curChunkSize)
            withContext(Dispatchers.IO) {
                RandomAccessFile(file, "r").use {
                    it.seek(chunk * chunkSize.toLong())
                    it.readFully(chunkBytes)
                }
            }
            val part = buildMultipartBody(BOUNDARY) {
                setType(MyMultipartBody.FORM)
                addFormDataPart("alt", "json")
                addFormDataPart("chunkNo", "${chunk + 1}")
                if (forumName.isNotEmpty()) addFormDataPart("forum_name", forumName)
                addFormDataPart("groupId", "1")
                addFormDataPart("height", "$height")
                addFormDataPart("isFinish", isFinish.booleanToString())
                addFormDataPart("is_bjh", "0")
                addFormDataPart("pic_water_type", picWatermarkType)
                addFormDataPart("resourceId", "$fileMd5$chunkSize")
                addFormDataPart("saveOrigin", isOriginImage.booleanToString())
                addFormDataPart("size", "$fileLength")
                if (forumName.isNotEmpty()) addFormDataPart("small_flow_fname", forumName)
                addFormDataPart("width", "$width")
                addFormDataPart("chunk", "file", chunkBytes.toRequestBody())
            }
            RetrofitTiebaApi.OFFICIAL_TIEBA_API.uploadPicture(part)
        }.catch {
            throw UploadPictureFailedException(it.getErrorCode(), it.getErrorMessage())
        }.last()
    }
}

class UploadPictureFailedException(
    override val code: Int = -1,
    override val message: String = "上传图片失败",
) : TiebaException(message)