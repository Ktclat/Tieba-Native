package com.huanchengfly.tieba.post.api.models.protos

import androidx.compose.foundation.text.appendInlineContent
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withAnnotation
import androidx.compose.ui.text.withStyle
import com.huanchengfly.tieba.post.App
import com.huanchengfly.tieba.post.R
import com.huanchengfly.tieba.post.arch.wrapImmutable
import com.huanchengfly.tieba.post.models.PhotoViewData
import com.huanchengfly.tieba.post.models.PicItem
import com.huanchengfly.tieba.post.ui.common.PbContentRender
import com.huanchengfly.tieba.post.ui.common.PicContentRender
import com.huanchengfly.tieba.post.ui.common.TextContentRender.Companion.appendText
import com.huanchengfly.tieba.post.ui.common.VideoContentRender
import com.huanchengfly.tieba.post.ui.common.VoiceContentRender
import com.huanchengfly.tieba.post.ui.common.theme.utils.ThemeUtils
import com.huanchengfly.tieba.post.ui.page.thread.SubPostItemData
import com.huanchengfly.tieba.post.ui.utils.getPhotoViewData
import com.huanchengfly.tieba.post.utils.EmoticonManager
import com.huanchengfly.tieba.post.utils.EmoticonUtil.emoticonString
import com.huanchengfly.tieba.post.utils.ImageUtil
import com.huanchengfly.tieba.post.utils.StringUtil
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList

val List<Abstract>.abstractText: String
    get() = joinToString(separator = "") {
        when (it.type) {
            0 -> it.text.replace(Regex(" {2,}"), " ")
            4 -> it.text

            else -> ""
        }
    }

val ThreadInfo.abstractText: String
    get() = richAbstract.joinToString(separator = "") {
        when (it.type) {
            0 -> it.text.replace(Regex(" {2,}"), " ")
            2 -> {
                EmoticonManager.registerEmoticon(it.text, it.c)
                "#(${it.c})"
            }

            else -> ""
        }
    }

val PostInfoList.abstractText: String
    get() = rich_abstract.joinToString(separator = "") {
        when (it.type) {
            0 -> it.text.replace(Regex(" {2,}"), " ")
            2 -> {
                EmoticonManager.registerEmoticon(it.text, it.c)
                "#(${it.c})"
            }

            else -> ""
        }
    }

val ThreadInfo.hasAgree: Int
    get() = agree?.hasAgree ?: 0
val ThreadInfo.hasAgreed: Boolean
    get() = hasAgree == 1
val ThreadInfo.hasAbstract: Boolean
    get() = richAbstract.any { (it.type == 0 && it.text.isNotBlank()) || it.type == 2 }

fun ThreadInfo.updateAgreeStatus(
    hasAgree: Int
) = if (agree != null) {
    if (hasAgree != agree.hasAgree) {
        if (hasAgree == 1) {
            copy(
                agreeNum = agreeNum + 1,
                agree = agree.copy(
                    agreeNum = agree.agreeNum + 1,
                    diffAgreeNum = agree.diffAgreeNum + 1,
                    hasAgree = 1
                )
            )
        } else {
            copy(
                agreeNum = agreeNum - 1,
                agree = agree.copy(
                    agreeNum = agree.agreeNum - 1,
                    diffAgreeNum = agree.diffAgreeNum - 1,
                    hasAgree = 0
                )
            )
        }
    } else {
        this
    }
} else {
    copy(
        agreeNum = if (hasAgree == 1) agreeNum + 1 else agreeNum - 1
    )
}

fun ThreadInfo.updateCollectStatus(
    newStatus: Int,
    markPostId: Long
) = if (collectStatus != newStatus) {
    this.copy(
        collectStatus = newStatus,
        collectMarkPid = markPostId.toString()
    )
} else {
    this
}

private fun Agree?.withPostVote(hasAgree: Int): Agree? {
    if ((this?.hasAgree ?: 0) == hasAgree) return this
    val previous = this ?: Agree()
    val delta = if (hasAgree == 1) 1L else -1L
    return previous.copy(
        hasAgree = hasAgree,
        agreeNum = (previous.agreeNum + delta).coerceAtLeast(0L),
        diffAgreeNum = previous.diffAgreeNum + delta,
    )
}

fun Post.updateAgreeStatus(hasAgree: Int): Post {
    val updated = agree.withPostVote(hasAgree)
    return if (updated === agree) this else copy(agree = updated)
}

fun SubPostList.updateAgreeStatus(hasAgree: Int): SubPostList {
    val updated = agree.withPostVote(hasAgree)
    return if (updated === agree) this else copy(agree = updated)
}

fun PostInfoList.updateAgreeStatus(
    hasAgree: Int,
) = if (agree != null) {
    if (hasAgree != agree.hasAgree) {
        if (hasAgree == 1) {
            copy(
                agree = agree.copy(
                    agreeNum = agree.agreeNum + 1,
                    diffAgreeNum = agree.diffAgreeNum + 1,
                    hasAgree = 1
                ),
                agree_num = agree_num + 1
            )
        } else {
            copy(
                agree = agree.copy(
                    agreeNum = agree.agreeNum - 1,
                    diffAgreeNum = agree.diffAgreeNum - 1,
                    hasAgree = 0
                ),
                agree_num = agree_num - 1
            )
        }
    } else {
        this
    }
} else {
    this
}

private val PbContent.picUrl: String
    get() =
        ImageUtil.getUrl(
            App.INSTANCE,
            true,
            originSrc,
            bigCdnSrc,
            bigSrc,
            dynamic_,
            cdnSrc,
            cdnSrcActive,
            src
        )

private fun PbContent.mediaSize(): Pair<Int, Int> {
    val parts = bsize.split(',', limit = 2)
    val parsedWidth = parts.getOrNull(0)?.toIntOrNull()
    val parsedHeight = parts.getOrNull(1)?.toIntOrNull()
    return when {
        parsedWidth != null && parsedWidth > 0 && parsedHeight != null && parsedHeight > 0 -> parsedWidth to parsedHeight
        width > 0 && height > 0 -> width to height
        else -> 1 to 1
    }
}

val List<PbContent>.plainText: String
    get() = renders.joinToString("\n") { it.toString() }

@OptIn(ExperimentalTextApi::class)
val List<PbContent>.renders: ImmutableList<PbContentRender>
    get() {
        val renders = mutableListOf<PbContentRender>()

        forEach {
            when (it.type) {
                0, 9, 18, 27, 40 -> {
                    if (it.text.trim() == "[图片]" && it.pictureSource().isNotBlank()) {
                        renders.add(it.asPicture())
                    } else renders.appendText(it.text)
                }

                1 -> {
                    val text = buildAnnotatedString {
                        appendInlineContent("link_icon", alternateText = "🔗")
                        withAnnotation(tag = "url", annotation = it.link) {
                            withStyle(
                                SpanStyle(
                                    color = Color(
                                        ThemeUtils.getColorByAttr(
                                            App.INSTANCE,
                                            R.attr.colorNewPrimary
                                        )
                                    )
                                )
                            ) {
                                append(it.text)
                            }
                        }
                    }
                    renders.appendText(text)
                }

                2 -> {
                    EmoticonManager.registerEmoticon(
                        it.text,
                        it.c
                    )
                    val emoticonText = "#(${it.c})".emoticonString
                    renders.appendText(emoticonText)
                }

                3, 20 -> {
                    if (it.pictureSource().isBlank()) renders.appendText("[图片]")
                    else renders.add(it.asPicture())
                }

                4 -> {
                    val text = buildAnnotatedString {
                        withAnnotation(tag = "user", annotation = "${it.uid}") {
                            withStyle(
                                SpanStyle(
                                    color = Color(
                                        ThemeUtils.getColorByAttr(
                                            App.INSTANCE,
                                            R.attr.colorNewPrimary
                                        )
                                    )
                                )
                            ) {
                                append(it.text)
                            }
                        }
                    }
                    renders.appendText(text)
                }

                5 -> {
                    if (it.src.isNotBlank()) {
                        val (width, height) = it.mediaSize()
                        renders.add(
                            VideoContentRender(
                                videoUrl = it.link,
                                picUrl = it.src,
                                webUrl = it.text,
                                width = width,
                                height = height
                            )
                        )
                    } else {
                        val text = buildAnnotatedString {
                            appendInlineContent("video_icon", alternateText = "🎥")
                            withAnnotation(tag = "url", annotation = it.text) {
                                withStyle(
                                    SpanStyle(
                                        color = Color(
                                            ThemeUtils.getColorByAttr(
                                                App.INSTANCE,
                                                R.attr.colorNewPrimary
                                            )
                                        )
                                    )
                                ) {
                                    append(App.INSTANCE.getString(R.string.tag_video))
                                    append(it.text)
                                }
                            }
                        }
                        renders.appendText(text)
                    }
                }

                10 -> {
                    renders.add(VoiceContentRender(it.voiceMD5, it.duringTime))
                }
            }
        }

        return renders.toImmutableList()
    }

private fun PbContent.pictureSource(): String =
    listOf(originSrc, bigCdnSrc, bigSrc, dynamic_, cdnSrc, cdnSrcActive, src, _static)
        .firstOrNull { it.isNotBlank() }.orEmpty()

private fun PbContent.asPicture(): PicContentRender {
    val (w, h) = mediaSize()
    val full = pictureSource()
    val thumbnail = if (type == 20) src else picUrl
    return PicContentRender(
        picUrl = thumbnail.ifBlank { full }, originUrl = full,
        showOriginBtn = showOriginalBtn == 1, originSize = originSize,
        picId = ImageUtil.getPicId(full), width = w, height = h,
    )
}

val Post.contentRenders: ImmutableList<PbContentRender>
    get() = content.renders.withGallery(id, this)

internal val SubPostList.contentRenders: ImmutableList<PbContentRender>
    get() = content.renders.withGallery(id)

private fun ImmutableList<PbContentRender>.withGallery(postId: Long, post: Post? = null): ImmutableList<PbContentRender> {
    if (none { it is PicContentRender }) return this
    val pictures = buildList {
        for (image in this@withGallery) {
            if (image !is PicContentRender) continue
            add(PicItem(
                picId = image.picId,
                picIndex = size + 1,
                url = image.picUrl,
                originUrl = image.originUrl,
                showOriginBtn = image.showOriginBtn,
                originSize = image.originSize,
                postId = postId,
            ))
        }
    }
    var index = 0
    return map { render ->
        if (render !is PicContentRender) render else {
            // Nested replies have their own gallery. Fetching the parent album loses the target.
            val gallery = if (post == null) PhotoViewData(picItems = pictures, index = index)
                else getPhotoViewData(post, pictures, index)
            index++
            render.copy(photoViewData = gallery)
        }
    }.toImmutableList()
}

val User.displayPortrait: String
    get() = portrait.ifBlank { portraith }

val User.bawuType: String?
    get() = if (is_bawu == 1) {
        if (bawu_type == "manager") "吧主" else "小吧主"
    } else null

val Post.subPostContents: ImmutableList<AnnotatedString>
    get() = sub_post_list?.sub_post_list?.map { it.getContentText(origin_thread_info?.author?.id) }
        ?.toImmutableList()
        ?: persistentListOf()

val Post.subPosts: ImmutableList<SubPostItemData>
    get() = sub_post_list?.sub_post_list?.map {
        val renders = it.contentRenders
        SubPostItemData(it.wrapImmutable(), renders.previewText(), renders = renders)
    }?.toImmutableList() ?: persistentListOf()

internal val SubPostList.previewBody: AnnotatedString
    get() = content.renders.previewText()

private fun List<PbContentRender>.previewText() = buildAnnotatedString {
    this@previewText.forEach { render ->
        val text = render.toAnnotationString()
        if (text.isEmpty()) append(render.toString()) else append(text)
    }
}

@OptIn(ExperimentalTextApi::class)
fun SubPostList.getContentText(threadAuthorId: Long? = null): AnnotatedString {
    val user = author ?: return previewBody
    if (user.name.isBlank() && user.nameShow.isBlank()) return previewBody
    val context = App.INSTANCE
    val displayName = StringUtil.getUsernameAnnotatedString(
        context, user.name, user.nameShow.takeIf { it.isNotBlank() },
    )
    val nameStyle = SpanStyle(
        color = Color(ThemeUtils.getColorByAttr(context, R.attr.colorNewPrimary)),
        fontWeight = FontWeight.Bold,
    )
    return buildAnnotatedString {
        withStyle(nameStyle) {
            if (user.id > 0) {
                withAnnotation("user", user.id.toString()) { append(displayName) }
            } else {
                append(displayName)
            }
        }
        if (user.id > 0 && user.id == threadAuthorId) appendInlineContent("Lz")
        append(": ")
        append(previewBody)
    }
}

/** Deleted and partial quotes may still carry displayable text and media without a navigable post. */
val OriginThreadInfo.openableThreadId: Long?
    get() = if (is_deleted == 1) null else tid.toLongOrNull()?.takeIf { it > 0L }
