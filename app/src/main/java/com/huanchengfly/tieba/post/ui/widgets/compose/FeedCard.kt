@file:OptIn(androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class)

package com.huanchengfly.tieba.post.ui.widgets.compose

import android.content.pm.ActivityInfo
import android.util.Log
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AssistChip
import androidx.compose.material3.AssistChipDefaults
import androidx.compose.material3.Badge
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card as MaterialCard
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme as Material3Theme
import androidx.compose.material3.ProvideTextStyle
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.movableContentOf
import androidx.compose.runtime.remember
import androidx.compose.ui.draw.alpha
import com.huanchengfly.tieba.post.ui.models.readLabel
import com.huanchengfly.tieba.post.ui.page.thread.hidesCommentIdentity
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.res.vectorResource
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.util.fastForEach
import androidx.compose.ui.util.fastForEachIndexed
import com.google.accompanist.systemuicontroller.rememberSystemUiController
import com.huanchengfly.tieba.post.R
import com.huanchengfly.tieba.post.api.models.protos.Media
import com.huanchengfly.tieba.post.api.models.protos.OriginThreadInfo
import com.huanchengfly.tieba.post.api.models.protos.PostInfoList
import com.huanchengfly.tieba.post.api.models.protos.SimpleForum
import com.huanchengfly.tieba.post.api.models.protos.ThreadInfo
import com.huanchengfly.tieba.post.api.models.protos.User
import com.huanchengfly.tieba.post.api.models.protos.VideoInfo
import com.huanchengfly.tieba.post.api.models.protos.abstractText
import com.huanchengfly.tieba.post.api.models.protos.displayPortrait
import com.huanchengfly.tieba.post.api.models.protos.openableThreadId
import com.huanchengfly.tieba.post.api.models.protos.renders
import com.huanchengfly.tieba.post.arch.BaseComposeActivity.Companion.LocalWindowSizeClass
import com.huanchengfly.tieba.post.arch.ImmutableHolder
import com.huanchengfly.tieba.post.arch.wrapImmutable
import com.huanchengfly.tieba.post.findActivity
import com.huanchengfly.tieba.post.goToActivity
import com.huanchengfly.tieba.post.ui.common.theme.compose.LocalDisplayPreferences
import com.huanchengfly.tieba.post.ui.models.feedId
import com.huanchengfly.tieba.post.ui.models.oldPost
import com.huanchengfly.tieba.post.ui.common.windowsizeclass.WindowWidthSizeClass
import com.huanchengfly.tieba.post.ui.page.photoview.PhotoViewActivity
import com.huanchengfly.tieba.post.ui.widgets.compose.video.DefaultVideoPlayerController
import com.huanchengfly.tieba.post.ui.widgets.compose.video.OnFullScreenModeChangedListener
import com.huanchengfly.tieba.post.ui.widgets.compose.video.VideoPlayerSource
import com.huanchengfly.tieba.post.ui.widgets.compose.video.rememberVideoPlayerController
import com.huanchengfly.tieba.post.utils.DateTimeUtils
import com.huanchengfly.tieba.post.utils.EmoticonUtil.emoticonString
import com.huanchengfly.tieba.post.utils.ImageUtil
import com.huanchengfly.tieba.post.utils.StringUtil
import com.huanchengfly.tieba.post.utils.StringUtil.getShortNumString
import kotlin.math.max
import kotlin.math.min
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf

@Composable
private fun UserHeader(
    userProvider: () -> ImmutableHolder<User>,
    timeProvider: () -> Int,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable RowScope.() -> Unit,
) {
    val context = LocalContext.current
    val user = remember(userProvider) { userProvider() }
    val time = remember(timeProvider) { timeProvider() }
    UserHeader(
        avatar = {
            Avatar(
                data = user.get { StringUtil.getAvatarUrl(displayPortrait) },
                size = Sizes.Small,
                contentDescription = stringResource(R.string.open_post_author_profile)
            )
        },
        name = {
            Text(
                text = StringUtil.getUsernameAnnotatedString(
                    context = LocalContext.current,
                    username = user.get { name },
                    nickname = user.get { nameShow },
                    color = LocalContentColor.current
                ),
                color = Material3Theme.colorScheme.onSurface
            )
        },
        onClick = onClick,
        desc = {
            if (time > 0) Text(
                text = DateTimeUtils.getRelativeTimeString(context, time.toString())
            )
        },
        content = content,
        modifier = modifier
    )
}

@Composable
fun UserHeader(
    nameProvider: () -> String,
    nameShowProvider: () -> String,
    portraitProvider: () -> String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    timeProvider: (() -> Int)? = null,
    content: @Composable RowScope.() -> Unit = {},
) {
    val context = LocalContext.current
    val name = remember(nameProvider) { nameProvider() }
    val nameShow = remember(nameShowProvider) { nameShowProvider() }
    val portrait = remember(portraitProvider) { portraitProvider() }
    val time = remember(timeProvider) { timeProvider?.invoke() }
    UserHeader(
        avatar = {
            Avatar(
                data = StringUtil.getAvatarUrl(portrait),
                size = Sizes.Small,
                contentDescription = null
            )
        },
        name = {
            Text(
                text = StringUtil.getUsernameAnnotatedString(
                    context = LocalContext.current,
                    username = name,
                    nickname = nameShow,
                    color = LocalContentColor.current
                ),
                color = Material3Theme.colorScheme.onSurface
            )
        },
        onClick = onClick,
        desc = (@Composable {
            Text(
                text = DateTimeUtils.getRelativeTimeString(
                    context,
                    time.toString()
                )
            )
        }).takeIf { time != null },
        content = content,
        modifier = modifier
    )
}


@Composable
fun Card(
    modifier: Modifier = Modifier,
    header: @Composable ColumnScope.() -> Unit = {},
    content: @Composable ColumnScope.() -> Unit = {},
    action: @Composable (ColumnScope.() -> Unit)? = null,
    onClick: (() -> Unit)? = null,
    contentPadding: PaddingValues = PaddingValues(horizontal = 16.dp),
) {
    val cardModifier = modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 4.dp)
    val colors = CardDefaults.cardColors(containerColor = Material3Theme.colorScheme.surfaceContainerLow)
    val body: @Composable ColumnScope.() -> Unit = {
        val verticalPadding = if (action == null) Modifier.padding(vertical = 14.dp) else Modifier.padding(top = 14.dp)
        Column(verticalPadding.padding(contentPadding)) {
            header()
            Column(
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.padding(top = 8.dp),
                content = content,
            )
            action?.invoke(this)
        }
    }
    if (onClick == null) {
        MaterialCard(modifier = cardModifier, colors = colors, content = body)
    } else {
        MaterialCard(onClick = onClick, modifier = cardModifier, colors = colors, content = body)
    }
}

@Composable
internal fun MediaCountBadge(count: Int, modifier: Modifier = Modifier) {
    Badge(
        modifier = modifier,
        containerColor = Material3Theme.colorScheme.inverseSurface,
        contentColor = Material3Theme.colorScheme.inverseOnSurface,
    ) {
        Icon(
            imageVector = ImageVector.vectorResource(R.drawable.ms_image),
            contentDescription = null,
            modifier = Modifier.size(12.dp),
        )
        Spacer(Modifier.width(4.dp))
        Text(count.toString(), style = Material3Theme.typography.labelSmall)
    }
}

@Composable
fun ThreadContent(
    modifier: Modifier = Modifier,
    title: String = "",
    abstractText: String = "",
    tabName: String = "",
    showTitle: Boolean = true,
    showAbstract: Boolean = true,
    isGood: Boolean = false,
    maxLines: Int = 5,
    highlightKeywords: ImmutableList<String> = persistentListOf(),
) {
    val content = buildAnnotatedString {
        if (showTitle) {
            withStyle(style = SpanStyle(fontWeight = FontWeight.Bold)) {
                if (isGood) {
                    withStyle(style = SpanStyle(color = Material3Theme.colorScheme.primary)) {
                        append(stringResource(id = R.string.tip_good))
                    }
                    append(" ")
                }

                if (tabName.isNotBlank()) {
                    append(tabName)
                    append(" | ")
                }

                append(title)
            }
        }
        if (showTitle && showAbstract) {
            append('\n')
        }
        if (showAbstract) {
            append(abstractText.emoticonString)
        }
    }

    HighlightText(
        text = content,
        modifier = Modifier
            .fillMaxWidth()
            .then(modifier),
        fontSize = 15.sp,
        lineSpacing = 0.8.sp,
        overflow = TextOverflow.Ellipsis,
        maxLines = maxLines,
        style = Material3Theme.typography.bodyLarge,
        highlightKeywords = highlightKeywords
    )
}

@Composable
fun FeedCardPlaceholder() {
    Card(
        header = { UserHeaderPlaceholder(avatarSize = Sizes.Small) },
        content = {
            Text(
                text = "TitlePlaceholder",
                style = Material3Theme.typography.titleMedium,
                fontSize = 15.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier
                    .loadingPlaceholder(
                        visible = true,

                    )
            )

            Text(
                text = "Text",
                style = Material3Theme.typography.bodyLarge,
                fontSize = 15.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier
                    .fillMaxWidth()
                    .loadingPlaceholder(
                        visible = true,

                    )
            )
        },
        action = {
            Row(modifier = Modifier.fillMaxWidth()) {
                repeat(3) {
                    ActionBtnPlaceholder(
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }
    )
}

@Composable
fun ForumInfoChip(
    imageUriProvider: () -> String?,
    nameProvider: () -> String,
    onClick: () -> Unit,
) {
    val imageUri = imageUriProvider()
    val name = nameProvider()
    AssistChip(
        onClick = onClick,
        label = {
            Text(
                stringResource(R.string.title_forum_name, name),
                style = Material3Theme.typography.labelMedium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        },
        leadingIcon = imageUri?.let { uri ->
            { Avatar(data = uri, contentDescription = null, modifier = Modifier.size(AssistChipDefaults.IconSize)) }
        },
    )
}

@Composable
private fun MediaPlaceholder(
    icon: @Composable () -> Unit,
    text: @Composable () -> Unit,
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
) {
    val content: @Composable () -> Unit = {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Box(Modifier.size(16.dp)) { icon() }
            ProvideTextStyle(Material3Theme.typography.labelLarge, content = text)
        }
    }
    if (onClick != null) {
        FilledTonalButton(
            onClick = onClick,
            modifier = modifier.heightIn(min = 48.dp),
            shapes = ButtonDefaults.shapes(),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
        ) { content() }
    } else {
        Surface(
            modifier = modifier,
            color = Material3Theme.colorScheme.secondaryContainer,
            contentColor = Material3Theme.colorScheme.onSecondaryContainer,
            shape = Material3Theme.shapes.medium,
        ) {
            Box(Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) { content() }
        }
    }
}

@Composable
private fun ThreadMedia(
    forumId: Long,
    forumName: String,
    threadId: Long?,
    modifier: Modifier = Modifier,
    medias: ImmutableList<ImmutableHolder<Media>> = persistentListOf(),
    videoInfo: ImmutableHolder<VideoInfo>? = null,
) {
    val context = LocalContext.current

    val photos = remember(medias) {
        medias.filter { holder ->
            holder.get { originPic.isNotBlank() || bigPic.isNotBlank() || dynamicPic.isNotBlank() || srcPic.isNotBlank() }
        }
    }
    val mediaCount = remember(photos) {
        photos.size
    }
    val hasPhoto = remember(mediaCount) { mediaCount > 0 }
    val isSinglePhoto = remember(mediaCount) { mediaCount == 1 }

    if (!hasPhoto && videoInfo == null) return
    val preferences = LocalDisplayPreferences.current
    val hideMedia = preferences.hideMedia

    val windowWidthSizeClass = LocalWindowSizeClass.current.widthSizeClass
    val singleMediaFraction = remember(windowWidthSizeClass) {
        if (windowWidthSizeClass == WindowWidthSizeClass.Compact)
            1f
        else 0.5f
    }

    Box(modifier = modifier) {
        if (videoInfo != null) {
            if (hideMedia) {
                MediaPlaceholder(
                    icon = {
                        Icon(
                            imageVector = ImageVector.vectorResource(R.drawable.ms_live_tv),
                            contentDescription = stringResource(id = R.string.desc_video)
                        )
                    },
                    text = {
                        Text(text = stringResource(id = R.string.desc_video))
                    },
                    modifier = Modifier.fillMaxWidth()
                )
            } else {
                val aspectRatio = remember(videoInfo) {
                    videoInfo.get {
                        if (thumbnailWidth > 0 && thumbnailHeight > 0) {
                            max(thumbnailWidth.toFloat() / thumbnailHeight, 16f / 9)
                        } else 16f / 9
                    }
                }
                VideoPlayer(
                    videoUrl = videoInfo.get { videoUrl },
                    thumbnailUrl = videoInfo.get { thumbnailUrl },
                    modifier = Modifier
                        .fillMaxWidth(singleMediaFraction)
                        .aspectRatio(aspectRatio)
                        .clip(RoundedCornerShape(8.dp)),
                )
            }
        } else if (hasPhoto) {
            val mediaWidthFraction = remember(isSinglePhoto, singleMediaFraction) {
                if (isSinglePhoto) singleMediaFraction else 1f
            }
            val mediaAspectRatio = remember(isSinglePhoto) {
                if (isSinglePhoto) 2f else 3f
            }
            val gallery = remember(photos) {
                com.huanchengfly.tieba.post.ui.utils.feedPictures(photos.map { it.get() })
            }
            if (hideMedia) {
                val photoViewData = remember(gallery, forumId, forumName, threadId) {
                    com.huanchengfly.tieba.post.ui.utils.feedPhotoData(gallery, forumId, forumName, threadId, 0)
                }
                MediaPlaceholder(
                    icon = {
                        Icon(
                            imageVector = ImageVector.vectorResource(if (isSinglePhoto) R.drawable.ms_photo else R.drawable.ms_photo_library),
                            contentDescription = stringResource(id = R.string.desc_photo)
                        )
                    },
                    text = {
                        Text(text = stringResource(id = R.string.btn_open_photos, mediaCount))
                    },
                    modifier = Modifier.fillMaxWidth(),
                    onClick = {
                        context.goToActivity<PhotoViewActivity> {
                            putExtra(
                                PhotoViewActivity.EXTRA_PHOTO_VIEW_DATA,
                                photoViewData
                            )
                        }
                    }
                )
            } else {
                val showMediaCount = remember(photos) { min(photos.size, 3) }
                val hasMoreMedia = remember(photos) { photos.size > 3 }
                val showMedias = remember(photos) { photos.subList(0, showMediaCount) }
                Box {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth(mediaWidthFraction)
                            .aspectRatio(mediaAspectRatio)
                            .clip(RoundedCornerShape(8.dp)),
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        showMedias.fastForEachIndexed { index, media ->
                            val photoViewData = remember(
                                index, photos, forumId, forumName, threadId
                            ) {
                                com.huanchengfly.tieba.post.ui.utils.feedPhotoData(gallery, forumId, forumName, threadId, index)
                            }
                            NetworkImage(
                                imageUri = remember(media, preferences.imageLoadType, context) {
                                    media.get {
                                        ImageUtil.getThumbnailUrl(
                                            context, preferences.imageLoadType, originPic, bigPic, dynamicPic, srcPic
                                        )
                                    }
                                },
                                contentDescription = null,
                                modifier = Modifier
                                    .fillMaxHeight()
                                    .weight(1f),
                                photoViewData = photoViewData,
                                contentScale = ContentScale.Crop,
                                enablePreview = true
                            )
                        }
                    }
                    if (hasMoreMedia) {
                        MediaCountBadge(
                            count = photos.size,
                            modifier = Modifier.align(Alignment.BottomEnd).padding(8.dp),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ThreadMedia(
    item: ImmutableHolder<ThreadInfo>,
    modifier: Modifier = Modifier,
) {
    ThreadMedia(
        forumId = item.get { forumId },
        forumName = item.get { forumName },
        threadId = item.get { feedId },
        medias = item.getImmutableList { media },
        videoInfo = item.get { videoInfo }?.wrapImmutable(),
        modifier = modifier,
    )
}

@Composable
private fun OriginThreadCard(
    originThreadInfo: ImmutableHolder<OriginThreadInfo>,
    modifier: Modifier = Modifier,
) {
    val contentRenders = remember(originThreadInfo) { originThreadInfo.get { content.renders } }
    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Column {
            contentRenders.fastForEach {
                it.Render()
            }
        }
        ThreadMedia(
            forumId = originThreadInfo.get { fid },
            forumName = originThreadInfo.get { fname },
            threadId = originThreadInfo.get { openableThreadId },
            medias = originThreadInfo.getImmutableList { media },
            videoInfo = originThreadInfo.get { video_info }?.wrapImmutable()
        )
    }
}

@Composable
internal fun QuotedThread(
    thread: ImmutableHolder<OriginThreadInfo>,
    onOpen: ((threadId: Long, forumId: Long) -> Unit)?,
    modifier: Modifier = Modifier,
) {
    val colors = CardDefaults.cardColors(containerColor = Material3Theme.colorScheme.surfaceContainer)
    val body: @Composable ColumnScope.() -> Unit = {
        OriginThreadCard(thread, modifier = Modifier.padding(16.dp))
    }
    val originId = thread.get { openableThreadId }
    if (onOpen == null || originId == null) {
        MaterialCard(modifier = modifier, shape = Material3Theme.shapes.small, colors = colors, content = body)
    } else {
        MaterialCard(
            onClick = { onOpen(originId, thread.get { fid }) },
            modifier = modifier,
            shape = Material3Theme.shapes.small,
            colors = colors,
            content = body,
        )
    }
}

@Composable
private fun ThreadForumInfo(
    item: ImmutableHolder<ThreadInfo>,
    onClick: (SimpleForum) -> Unit,
) {
    val hasForumInfo = remember(item) { item.isNotNull { forumInfo } }
    if (hasForumInfo) {
        val forumInfo = remember(item) { item.getImmutable { forumInfo!! } }
        ThreadForumInfo(
            forumName = forumInfo.get { name },
            forumAvatar = forumInfo.get { avatar },
            onClick = { onClick(forumInfo.get()) }
        )
    }
}

@Composable
private fun ThreadForumInfo(
    forumName: String,
    forumAvatar: String?,
    onClick: () -> Unit,
) {
    val hasForum = remember(forumName) { forumName.isNotBlank() }
    if (hasForum) {
        ForumInfoChip(
            imageUriProvider = { forumAvatar },
            nameProvider = { forumName },
            onClick = onClick
        )
    }
}

@Composable
fun ThreadReplyBtn(
    replyNum: Int,
    onClick: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    ActionBtn(
        icon = {
            Icon(
                imageVector = ImageVector.vectorResource(id = R.drawable.ms_chat_bubble),
                contentDescription = stringResource(id = R.string.desc_comment),
            )
        },
        text = {
            Text(
                text = if (replyNum == 0)
                    stringResource(id = R.string.title_reply)
                else replyNum.getShortNumString()
            )
        },
        modifier = modifier,
        onClick = onClick,
        color = Material3Theme.colorScheme.onSurfaceVariant,
    )
}

@Composable
fun ThreadAgreeBtn(
    hasAgree: Boolean,
    agreeNum: Int,
    onClick: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    val contentColor =
        if (hasAgree) Material3Theme.colorScheme.primary else Material3Theme.colorScheme.onSurfaceVariant
    val animatedColor by animateColorAsState(contentColor, Material3Theme.motionScheme.fastEffectsSpec(), label = "agreeBtnContentColor")

    ActionBtn(
        icon = {
            Icon(
                imageVector = ImageVector.vectorResource(if (hasAgree) R.drawable.ms_favorite_filled else R.drawable.ms_favorite),
                contentDescription = stringResource(id = R.string.desc_like),
            )
        },
        text = {
            Text(
                text = if (agreeNum == 0)
                    stringResource(id = R.string.title_agree)
                else agreeNum.getShortNumString()
            )
        },
        modifier = if (onClick == null) modifier else modifier.semantics { selected = hasAgree },
        color = animatedColor,
        onClick = onClick
    )
}

@Composable
fun ThreadShareBtn(
    shareNum: Long,
    onClick: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    ActionBtn(
        icon = {
            Icon(
                imageVector = ImageVector.vectorResource(R.drawable.ms_swap_calls),
                contentDescription = stringResource(id = R.string.desc_share),
            )
        },
        text = {
            Text(
                text = if (shareNum == 0L)
                    stringResource(id = R.string.title_share)
                else shareNum.getShortNumString()
            )
        },
        modifier = modifier,
        onClick = onClick,
        color = Material3Theme.colorScheme.onSurfaceVariant,
    )
}

@Composable
fun FeedCard(
    item: ImmutableHolder<ThreadInfo>,
    onClick: (ThreadInfo) -> Unit,
    onAgree: (ThreadInfo) -> Unit,
    modifier: Modifier = Modifier,
    onClickReply: ((ThreadInfo) -> Unit)? = null,
    onClickUser: (User) -> Unit = {},
    onClickForum: (SimpleForum) -> Unit = {},
    onClickOriginThread: ((threadId: Long, forumId: Long) -> Unit)? = null,
    onShare: ((ThreadInfo) -> Unit)? = null,
    reading: com.huanchengfly.tieba.post.models.ThreadHistoryInfoBean? = null,
    dislikeAction: @Composable () -> Unit = {},
) {
    Card(
        header = {
            val author = remember(item) { item.getNullableImmutable { author } }
            author?.let {
                UserHeader(
                    userProvider = { it },
                    timeProvider = { item.get { if (lastReplyer != null && createTime > 0) createTime else lastTimeInt } },
                    onClick = {
                        onClickUser(it.get())
                    },
                ) { dislikeAction() }
            }
        },
        content = {
            val preview = remember(item) { item.get { abstractText } }
            ThreadContent(
                title = item.get { title },
                abstractText = preview,
                tabName = item.get { tabName },
                showTitle = item.get { isNoTitle != 1 && title.isNotBlank() },
                showAbstract = preview.isNotBlank(),
                isGood = item.get { isGood == 1 },
            )

            ThreadMedia(
                item = item,
            )

            item.getNullableImmutable { origin_thread_info }
                .takeIf { item.get { is_share_thread } == 1 }?.let {
                    QuotedThread(it, onClickOriginThread)
                }

            ThreadForumInfo(item = item, onClick = onClickForum)
            val age = LocalDisplayPreferences.current.oldPostDays
            if (age > 0 && item.get { oldPost(age, System.currentTimeMillis()) }) {
                Text("旧帖 · 发布已满 ${age} 天", style = Material3Theme.typography.labelMedium,
                    color = Material3Theme.colorScheme.tertiary)
            }
            val last = item.get { lastReplyer }?.takeUnless { it.hidesCommentIdentity }
            val name = last?.let { it.nameShow.ifBlank { it.name } }?.takeIf { it.isNotBlank() }
            if (name != null) {
                val time = item.get { lastTimeInt }.takeIf { it > 0 }?.let {
                    DateTimeUtils.getRelativeTimeString(LocalContext.current, it.toString())
                }
                Text(listOfNotNull("最后回复  $name", time).joinToString(" · "),
                    maxLines = 1, overflow = TextOverflow.Ellipsis, style = Material3Theme.typography.labelMedium,
                    color = Material3Theme.colorScheme.onSurfaceVariant)
            }
            if (reading != null) Text(reading.readLabel(item.get { replyNum }),
                style = Material3Theme.typography.labelMedium, color = Material3Theme.colorScheme.primary)
        },
        action = {
            Row(modifier = Modifier.fillMaxWidth()) {
                ThreadShareBtn(
                    shareNum = item.get { shareNum },
                    onClick = onShare?.let { share -> { share(item.get()) } },
                    modifier = Modifier.weight(1f)
                )

                ThreadReplyBtn(
                    replyNum = item.get { replyNum },
                    onClick = onClickReply?.let { reply -> { reply(item.get()) } },
                    modifier = Modifier.weight(1f)
                )

                ThreadAgreeBtn(
                    hasAgree = item.get { agree?.hasAgree == 1 },
                    agreeNum = item.get { agreeNum },
                    onClick = { onAgree(item.get()) },
                    modifier = Modifier.weight(1f)
                )
            }
        },
        onClick = { onClick(item.get()) },
        modifier = if (reading != null && LocalDisplayPreferences.current.dimVisited &&
            (reading.replyCount ?: Int.MAX_VALUE) >= item.get { replyNum }) modifier.alpha(.72f) else modifier,
    )
}

@Composable
fun FeedCard(
    item: ImmutableHolder<PostInfoList>,
    onClick: (PostInfoList) -> Unit,
    onAgree: (PostInfoList) -> Unit,
    modifier: Modifier = Modifier,
    onClickReply: ((PostInfoList) -> Unit)? = null,
    onClickUser: (id: Long) -> Unit = {},
    onClickForum: (name: String) -> Unit = {},
    onClickOriginThread: ((threadId: Long, forumId: Long) -> Unit)? = null,
) {
    Card(
        header = {
            UserHeader(
                nameProvider = { item.get { user_name } },
                nameShowProvider = { item.get { name_show } },
                portraitProvider = { item.get { user_portrait } },
                timeProvider = { item.get { create_time } },
                onClick = {
                    onClickUser(item.get { user_id })
                },
            )
        },
        content = {
            val showTitle = item.get { is_ntitle != 1 && title.isNotBlank() }
            val preview = remember(item) { item.get { abstractText } }
            ThreadContent(
                title = item.get { title },
                abstractText = preview,
                showTitle = showTitle,
                showAbstract = preview.isNotBlank() && (!showTitle || preview.trim() != item.get { title }.trim()),
            )

            ThreadMedia(
                forumId = item.get { forum_id },
                forumName = item.get { forum_name },
                threadId = item.get { thread_id },
                medias = item.getImmutableList { media },
                videoInfo = item.getNullableImmutable { video_info }
            )

            item.getNullableImmutable { origin_thread_info }
                .takeIf { item.get { is_share_thread } == 1 }?.let {
                    QuotedThread(it, onClickOriginThread)
                }

            ThreadForumInfo(
                forumName = item.get { forum_name },
                forumAvatar = null,
                onClick = { onClickForum(item.get { forum_name }) }
            )
        },
        action = {
            Row(modifier = Modifier.fillMaxWidth()) {
                ThreadShareBtn(
                    shareNum = item.get { share_num }.toLong(),
                    modifier = Modifier.weight(1f)
                )

                ThreadReplyBtn(
                    replyNum = item.get { reply_num },
                    onClick = onClickReply?.let { reply -> { reply(item.get()) } },
                    modifier = Modifier.weight(1f)
                )

                ThreadAgreeBtn(
                    hasAgree = item.get { agree?.hasAgree == 1 },
                    agreeNum = item.get { agree_num },
                    onClick = { onAgree(item.get()) },
                    modifier = Modifier.weight(1f)
                )
            }
        },
        onClick = { onClick(item.get()) },
        modifier = modifier,
    )
}

@Composable
private fun ActionBtnPlaceholder(
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = Modifier
            .padding(vertical = 16.dp)
            .then(modifier),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
    ) {
        Text(
            text = "Button",
            style = Material3Theme.typography.labelMedium,
            modifier = Modifier
                .loadingPlaceholder(
                    visible = true,

                ),
        )
    }
}

@Composable
private fun ActionBtn(
    icon: @Composable () -> Unit,
    text: @Composable () -> Unit,
    modifier: Modifier = Modifier,
    color: Color = LocalContentColor.current,
    onClick: (() -> Unit)? = null,
) {
    val content: @Composable () -> Unit = {
        Box(Modifier.size(18.dp)) { icon() }
        Spacer(Modifier.width(8.dp))
        ProvideTextStyle(Material3Theme.typography.labelMedium, content = text)
    }
    val target = modifier.heightIn(min = 48.dp)
    if (onClick != null) {
        TextButton(
            onClick = onClick,
            modifier = target,
            shapes = ButtonDefaults.shapes(),
            colors = ButtonDefaults.textButtonColors(contentColor = color),
            contentPadding = PaddingValues(horizontal = 6.dp),
        ) { content() }
    } else {
        Row(target, verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center) {
            ProvideContentColor(color = color, content = content)
        }
    }
}

@Composable
fun VideoPlayer(
    videoUrl: String,
    thumbnailUrl: String,
    modifier: Modifier = Modifier,
    title: String = "",
) {
    val context = LocalContext.current
    if (!LocalShouldLoad.current) {
        Spacer(modifier)
        return
    }
    val systemUiController = rememberSystemUiController()
    val videoPlayerController = rememberVideoPlayerController(
        source = VideoPlayerSource.Network(videoUrl),
        thumbnailUrl = thumbnailUrl,
        fullScreenModeChangedListener = object : OnFullScreenModeChangedListener {
            override fun onFullScreenModeChanged(isFullScreen: Boolean) {
                Log.i("VideoPlayer", "onFullScreenModeChanged $isFullScreen")
                systemUiController.isStatusBarVisible = !isFullScreen
                systemUiController.isNavigationBarVisible = !isFullScreen
                if (isFullScreen) {
                    context.findActivity()?.requestedOrientation =
                        ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE
                } else {
                    context.findActivity()?.requestedOrientation =
                        ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
                }
            }
        }
    )

    val fullScreen by (videoPlayerController as DefaultVideoPlayerController).collect { isFullScreen }
    val videoPlayerContent = remember(videoPlayerController) {
        movableContentOf { isFullScreen: Boolean, playerModifier: Modifier ->
            com.huanchengfly.tieba.post.ui.widgets.compose.video.VideoPlayer(
                videoPlayerController = videoPlayerController,
                modifier = playerModifier,
                backgroundColor = if (isFullScreen) Color.Black else Color.Transparent
            )
        }
    }

    if (fullScreen) {
        Spacer(
            modifier = modifier
        )
        FullScreen {
            videoPlayerContent(
                true,
                Modifier.fillMaxSize()
            )
        }
    } else {
        videoPlayerContent(
            false,
            modifier
        )
    }
}

@Preview("FeedCardPreview")
@Composable
fun FeedCardPreview() {
    FeedCard(
        item = wrapImmutable(
            ThreadInfo(
                title = "预览",
                author = User(),
                lastTimeInt = (System.currentTimeMillis() / 1000).toInt()
            )
        ),
        onClick = {},
        onAgree = {},
        modifier = Modifier.background(Material3Theme.colorScheme.surfaceContainerLow)
    )
}
