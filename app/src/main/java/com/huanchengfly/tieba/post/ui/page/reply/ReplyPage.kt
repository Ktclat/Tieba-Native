@file:OptIn(androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class)

package com.huanchengfly.tieba.post.ui.page.reply

import android.content.ActivityNotFoundException
import android.content.Intent
import android.content.pm.PackageManager
import android.content.res.ColorStateList
import android.net.Uri
import androidx.compose.runtime.rememberCoroutineScope
import kotlinx.coroutines.launch
import android.os.Build
import android.os.Parcelable
import kotlinx.parcelize.Parcelize
import android.util.TypedValue
import android.view.ContextThemeWrapper
import android.view.View
import android.view.ViewTreeObserver
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.imeAnimationTarget
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsBottomHeight
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.TextButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.res.vectorResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.widget.addTextChangedListener
import com.github.panpf.sketch.compose.AsyncImage
import com.google.android.material.textfield.TextInputLayout
import com.huanchengfly.tieba.post.R
import com.huanchengfly.tieba.post.arch.collectPartialAsState
import com.huanchengfly.tieba.post.arch.pageViewModel
import com.huanchengfly.tieba.post.repository.ReplyRequest
import com.huanchengfly.tieba.post.repository.ReplySubmissionState
import com.huanchengfly.tieba.post.toastShort
import com.huanchengfly.tieba.post.ui.common.theme.compose.LocalAppDarkTheme
import com.huanchengfly.tieba.post.ui.page.destinations.LoginPageDestination
import com.huanchengfly.tieba.post.ui.page.destinations.ReplyPageDestination
import com.huanchengfly.tieba.post.ui.page.destinations.ThreadPageDestination
import com.huanchengfly.tieba.post.ui.page.reply.ReplyPanelType.EMOJI
import com.huanchengfly.tieba.post.ui.page.reply.ReplyPanelType.IMAGE
import com.huanchengfly.tieba.post.ui.page.reply.ReplyPanelType.NONE
import androidx.compose.foundation.layout.imeNestedScroll
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import com.huanchengfly.tieba.post.App
import kotlinx.coroutines.CancellationException
import com.huanchengfly.tieba.post.ui.widgets.compose.BackNavigationIcon
import com.huanchengfly.tieba.post.ui.widgets.compose.MyBackHandler
import com.huanchengfly.tieba.post.ui.widgets.edittext.widget.UndoableEditText
import com.huanchengfly.tieba.post.utils.AccountUtil
import com.huanchengfly.tieba.post.utils.Emoticon
import com.huanchengfly.tieba.post.utils.EmoticonManager
import com.huanchengfly.tieba.post.utils.StringUtil
import com.huanchengfly.tieba.post.utils.appPreferences
import com.huanchengfly.tieba.post.utils.hideKeyboard
import com.huanchengfly.tieba.post.utils.showKeyboard
import com.ramcosta.composedestinations.annotation.Destination
import com.ramcosta.composedestinations.navigation.DestinationsNavigator
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filter

@Parcelize
internal data class ReplyArgs(
    val forumId: Long,
    val forumName: String,
    val threadId: Long,
    val postId: Long? = null,
    val subPostId: Long? = null,
    val replyUserId: Long? = null,
    val replyUserName: String? = null,
    val replyUserPortrait: String? = null,
) : Parcelable

internal val ReplyArgs.hasValidTarget: Boolean
    get() = forumId > 0L && forumName.isNotBlank() && threadId > 0L

@OptIn(
    ExperimentalLayoutApi::class,
    ExperimentalMaterial3Api::class,
)
@Composable
internal fun ReplyPageContent(
    viewModel: ReplyViewModel,
    onBack: () -> Unit,
    forumId: Long,
    forumName: String,
    threadId: Long,
    postId: Long? = null,
    subPostId: Long? = null,
    replyUserId: Long? = null,
    replyUserName: String? = null,
    replyUserPortrait: String? = null,
    tbs: String? = null,
    accountId: String,
    onThreadPublished: ((Long) -> Unit)? = null,
    inline: Boolean = false,
) {
    val newThread = onThreadPublished != null
    val context = LocalContext.current
    suspend fun readDraft(target: ReplyDrafts.Target): String? = try {
        ReplyDrafts.read(target)
    } catch (cancelled: CancellationException) {
        throw cancelled
    } catch (_: Exception) {
        context.toastShort(R.string.reply_draft_unavailable)
        null
    }
    val draft = remember(accountId, forumId, threadId, postId, subPostId) {
        if (newThread) ReplyDrafts.threadTarget(accountId, forumId)
        else ReplyDrafts.target(accountId, threadId, postId, subPostId)
    }
    val draftEditor = ReplyDrafts.Editor(
        forumId, forumName, if (newThread) 0 else threadId, postId, subPostId,
        replyUserId, replyUserName, replyUserPortrait,
    )
    val titleDraft = remember(accountId, forumId) { ReplyDrafts.threadTarget(accountId, forumId, title = true) }
    var title by remember(titleDraft) { mutableStateOf("") }
    var titleEdited by remember(titleDraft) { mutableStateOf(false) }
    LaunchedEffect(newThread, titleDraft) {
        if (newThread) {
            val saved = readDraft(titleDraft)
            if (!titleEdited) title = saved.orEmpty()
        }
    }
    val submission by viewModel.submission.collectAsState()
    val isReplying = submission is ReplySubmissionState.Sending ||
        submission is ReplySubmissionState.Sent || submission is ReplySubmissionState.ThreadPublished
    val curKeyboardType by viewModel.uiState.collectPartialAsState(
        prop1 = ReplyUiState::replyPanelType,
        initial = NONE
    )
    val selectedImageList by viewModel.uiState.collectPartialAsState(
        prop1 = ReplyUiState::selectedImageList,
        initial = persistentListOf()
    )
    val isOriginImage by viewModel.uiState.collectPartialAsState(
        prop1 = ReplyUiState::isOriginImage,
        initial = false
    )

    val mediaScope = rememberCoroutineScope()
    var copying by remember(draft) { mutableStateOf(false) }
    var mediaReady by remember(draft) { mutableStateOf(false) }
    LaunchedEffect(draft) {
        val (uris, original) = ReplyDrafts.attachments(draft)
        if (uris.isNotEmpty()) {
            viewModel.send(ReplyUiIntent.AddImage(uris))
            viewModel.send(ReplyUiIntent.ToggleIsOriginImage(original))
        }
        mediaReady = true
    }
    val keyboardController = LocalSoftwareKeyboardController.current
    var initialText by remember { mutableStateOf("") }
    var waitEditTextToSet by remember { mutableStateOf(false) }
    var editTextView by remember { mutableStateOf<UndoableEditText?>(null) }
    fun getText(): String {
        return editTextView?.text?.toString().orEmpty()
    }

    fun insertEmoticon(text: String) {
        editTextView?.apply {
            val buffer = editableText
            val start = selectionStart.coerceIn(0, buffer.length)
            val end = selectionEnd.coerceIn(0, buffer.length)
            val from = minOf(start, end)
            buffer.replace(from, maxOf(start, end), StringUtil.getEmoticonContent(this, text))
            setSelection((from + text.length).coerceAtMost(buffer.length))
        }
    }

    var curText by remember(draft) { mutableStateOf("") }
    var edited by remember(draft) { mutableStateOf(false) }
    LaunchedEffect(draft) {
        val saved = readDraft(draft)
        if (edited || saved.isNullOrEmpty()) return@LaunchedEffect
        val editor = editTextView
        if (editor == null) {
            initialText = saved
            waitEditTextToSet = true
        } else {
            editor.post {
                if (editor.isAttachedToWindow && !edited && editTextView === editor) {
                    editor.setText(StringUtil.getEmoticonContent(editor, saved))
                    editor.setSelection(editor.length())
                }
            }
        }
    }
    val textLength = curText.length
    val onSent = submission as? ReplySubmissionState.Sent
    LaunchedEffect(onSent) {
        if (onSent != null) {
            ReplyDrafts.clear(draft)
            if (onSent.expInc.isEmpty()) context.toastShort(R.string.toast_reply_success_default)
            else context.toastShort(R.string.toast_reply_success, onSent.expInc)
            onBack()
        }
    }
    val published = submission as? ReplySubmissionState.ThreadPublished
    LaunchedEffect(published) {
        if (published != null) {
            ReplyDrafts.clear(draft)
            ReplyDrafts.clear(titleDraft)
            context.toastShort(R.string.post_published)
            onThreadPublished?.invoke(published.threadId)
        }
    }
    BackHandler(enabled = isReplying) {}

    var closingPanel by remember { mutableStateOf(false) }
    var startClosingAnimation by remember { mutableStateOf(false) }

    fun showKeyboard() {
        editTextView?.apply {
            if (isAttachedToWindow) showKeyboard(context, this)
        }
        keyboardController?.show()
    }

    fun hideKeyboard() {
        editTextView?.apply {
            hideKeyboard(context, this)
            clearFocus()
        }
        keyboardController?.hide()
    }

    fun switchToPanel(type: ReplyPanelType) {
        if (curKeyboardType == type || type == NONE) {
            if (curKeyboardType != NONE) {
                showKeyboard()
                closingPanel = !inline
                startClosingAnimation = false
            }
            viewModel.send(ReplyUiIntent.SwitchPanel(NONE))
        } else {
            hideKeyboard()
            viewModel.send(ReplyUiIntent.SwitchPanel(type))
        }
    }

    if (!inline) {
        MyBackHandler(
            enabled = !isReplying && curKeyboardType != NONE,
            currentScreen = ReplyPageDestination
        ) { switchToPanel(NONE) }
    }

    val density = LocalDensity.current
    val imeInset = WindowInsets.ime
    val imeAnimationTargetInset = WindowInsets.imeAnimationTarget

    val imeCurrentHeight by produceState(initialValue = 0, imeInset, density) {
        snapshotFlow { imeInset.getBottom(density) }
            .distinctUntilChanged()
            .collect { value = it }
    }
    val imeAnimationTargetHeight by produceState(
        initialValue = 0,
        imeAnimationTargetInset,
        density
    ) {
        snapshotFlow { imeAnimationTargetInset.getBottom(density) }
            .distinctUntilChanged()
            .collect { value = it }
    }
    val imeAnimationEnd by remember { derivedStateOf { imeCurrentHeight == imeAnimationTargetHeight } }
    val imeVisibleHeightPx by produceState(
        initialValue = remember { context.appPreferences.imeHeight },
        imeAnimationTargetInset,
        density
    ) {
        snapshotFlow { imeAnimationTargetInset.getBottom(density) }
            .filter { it > 0 }
            .distinctUntilChanged()
            .collect {
                context.appPreferences.imeHeight = it
                value = it
            }
    }

    // A stored IME height can come from a different orientation or display density.
    // Leave room for the title, body and toolbar even before the keyboard first opens.
    val maxPanelHeight = (LocalConfiguration.current.screenHeightDp.dp * 0.36f)
        .coerceIn(150.dp, if (inline) 224.dp else 300.dp)
    val panelHeight = with(density) { imeVisibleHeightPx.toDp() }.coerceIn(150.dp, maxPanelHeight)

    LaunchedEffect(closingPanel, imeAnimationEnd) {
        if (closingPanel) {
            if (!startClosingAnimation && !imeAnimationEnd) {
                startClosingAnimation = true
            } else if (startClosingAnimation && imeAnimationEnd) {
                closingPanel = false
                startClosingAnimation = false
            }
        }
    }

    val canSend = mediaReady && !copying && !isReplying && (!newThread || title.isNotBlank()) &&
        (curText.isNotBlank() || selectedImageList.isNotEmpty())
    fun submit() {
        viewModel.submit(ReplyRequest(
            content = getText(), forumId = forumId, forumName = forumName, threadId = threadId,
            tbs = tbs.orEmpty(), postId = postId, subPostId = subPostId, replyUserId = replyUserId,
            replyUserName = replyUserName, replyUserPortrait = replyUserPortrait,
            imageUris = selectedImageList, isOriginImage = isOriginImage, accountId = accountId,
            newThreadTitle = if (newThread) title else null,
        ))
    }

    fun acceptImages(uris: List<Uri>) {
        if (uris.isEmpty() || copying || isReplying) return
        copying = true
        mediaScope.launch {
            try {
                val files = ReplyDrafts.attach(draft, draftEditor, uris)
                viewModel.send(ReplyUiIntent.AddImage(files))
                viewModel.send(ReplyUiIntent.SwitchPanel(IMAGE))
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                context.toastShort(R.string.draft_image_failed)
            } finally {
                copying = false
            }
        }
    }

    // Keep the result registered for the lifetime of the editor, including IME/panel changes.
    val documents = rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments(), ::acceptImages)
    val picker = rememberLauncherForActivityResult(
        ActivityResultContracts.PickMultipleVisualMedia(MAX_POST_IMAGES), ::acceptImages,
    )
    fun chooseImages() {
        hideKeyboard()
        try {
            if (context.appPreferences.doNotUsePhotoPicker) documents.launch(arrayOf("image/*"))
            else picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
        } catch (_: ActivityNotFoundException) {
            context.toastShort(R.string.reply_no_picker)
        }
    }

    val textFieldScrollState = rememberScrollState()

    val parentModifier = if (inline) Modifier.fillMaxWidth() else Modifier.fillMaxSize().navigationBarsPadding().then(
        if (curKeyboardType != NONE || closingPanel) Modifier.consumeWindowInsets(WindowInsets.ime)
        else Modifier
    )

    fun getDispatchUri(): Uri {
        return if (postId != null) {
            Uri.parse("com.baidu.tieba://unidispatch/pb?obj_locate=comment_lzl_cut_guide&obj_source=wise&obj_name=index&obj_param2=chrome&has_token=0&qd=scheme&refer=tieba.baidu.com&wise_sample_id=3000232_2&hightlight_anchor_pid=${postId}&is_anchor_to_comment=1&comment_sort_type=0&fr=bpush&tid=${threadId}")
        } else {
            Uri.parse("com.baidu.tieba://unidispatch/pb?obj_locate=pb_reply&obj_source=wise&obj_name=index&obj_param2=chrome&has_token=0&qd=scheme&refer=tieba.baidu.com&wise_sample_id=3000232_2-99999_9&fr=bpush&tid=${threadId}")
        }
    }

    fun launchOfficialApp() {
        val intent = Intent(Intent.ACTION_VIEW).setData(getDispatchUri())
            .setPackage("com.baidu.tieba")
        val resolveInfos =
            context.packageManager.queryIntentActivities(
                intent,
                PackageManager.MATCH_DEFAULT_ONLY
            ).filter { it.activityInfo.packageName != context.packageName }
        try {
            if (resolveInfos.isNotEmpty()) {
                context.startActivity(intent)
            } else {
                context.toastShort(R.string.toast_official_client_not_install)
            }
        } catch (e: ActivityNotFoundException) {
            context.toastShort(R.string.toast_official_client_not_install)
        }
    }

    Column(modifier = parentModifier) {
        if (inline) {
            if (!replyUserName.isNullOrBlank()) {
                Text(
                    stringResource(R.string.hint_reply, replyUserName),
                    modifier = Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = 8.dp),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1, overflow = TextOverflow.Ellipsis,
                )
            }
        } else {
            TopAppBar(
                title = {
                    Text(if (newThread) stringResource(R.string.title_post_in_forum, forumName) else stringResource(R.string.title_reply),
                        maxLines = 1, overflow = TextOverflow.Ellipsis)
                },
                navigationIcon = { BackNavigationIcon(onBackPressed = { if (!isReplying) onBack() }) },
                actions = {
                    Text(
                        "$textLength",
                        style = MaterialTheme.typography.labelMedium,
                        modifier = Modifier.padding(horizontal = 16.dp),
                    )
                },
            )
        }
        if (newThread) {
            OutlinedTextField(
                value = title,
                onValueChange = {
                    titleEdited = true
                    title = it.replace("\n", "")
                    ReplyDrafts.save(titleDraft, title, draftEditor)
                },
                label = { Text(stringResource(R.string.post_title_hint)) },
                enabled = !isReplying,
                singleLine = true,
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
            )
        }
        Box(
            modifier = (if (inline) Modifier.heightIn(max = 104.dp) else Modifier.weight(1f))
                .fillMaxWidth()
                .imeNestedScroll(),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp)
                    .verticalScroll(textFieldScrollState)
            ) {
                val dark = LocalAppDarkTheme.current
                val colors = MaterialTheme.colorScheme
                val borderColors = remember(colors) {
                    ColorStateList(
                        arrayOf(
                            intArrayOf(-android.R.attr.state_enabled),
                            intArrayOf(android.R.attr.state_focused),
                            intArrayOf(android.R.attr.state_hovered),
                            intArrayOf(),
                        ),
                        intArrayOf(
                            colors.onSurface.copy(alpha = 0.12f).toArgb(),
                            colors.primary.toArgb(), colors.onSurface.toArgb(), colors.outline.toArgb(),
                        ),
                    )
                }
                val labelColor = remember(colors) { ColorStateList.valueOf(colors.onSurfaceVariant.toArgb()) }
                val focusColor = remember(colors) { ColorStateList.valueOf(colors.primary.toArgb()) }
                val bodySize = with(density) { MaterialTheme.typography.bodyLarge.fontSize.toPx() }
                AndroidView(
                    factory = { ctx ->
                        val themed = ContextThemeWrapper(ctx, if (dark) R.style.AppTheme_Dark else R.style.AppTheme)
                        val input = View.inflate(themed, R.layout.layout_reply_edit_text, null) as TextInputLayout
                        input.findViewById<UndoableEditText>(R.id.edit_text).apply {
                            editTextView = this
                            if (newThread) {
                                input.hint = ctx.getString(R.string.post_body_hint)
                            } else if (inline) {
                                input.hint = ctx.getString(R.string.reply_inline_message)
                                minLines = 1
                            } else if (postId != null && postId > 0L && !replyUserName.isNullOrBlank()) {
                                input.hint = ctx.getString(R.string.hint_reply, replyUserName)
                            }
                            setOnFocusChangeListener { _, hasFocus ->
                                if (hasFocus) {
                                    viewModel.send(ReplyUiIntent.SwitchPanel(NONE))
                                }
                            }
                            addTextChangedListener(
                                afterTextChanged = {
                                    val text = it?.toString().orEmpty()
                                    if (viewModel.submission.value !is ReplySubmissionState.Sent &&
                                        viewModel.submission.value !is ReplySubmissionState.ThreadPublished
                                    ) {
                                        edited = true
                                        curText = text
                                        ReplyDrafts.save(draft, text, draftEditor)
                                    }
                                }
                            )
                            if (waitEditTextToSet) {
                                waitEditTextToSet = false
                                this.setText(StringUtil.getEmoticonContent(this, initialText))
                                this.setSelection(length())
                            }
                        }
                        input
                    },
                    update = { input ->
                        input.setBoxStrokeColorStateList(borderColors)
                        input.defaultHintTextColor = labelColor
                        input.hintTextColor = focusColor
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                            input.cursorColor = focusColor
                        }
                        input.editText?.apply {
                            isEnabled = !isReplying
                            setTextColor(colors.onSurface.toArgb())
                            setHintTextColor(labelColor)
                            setTextSize(TypedValue.COMPLEX_UNIT_PX, bodySize)
                        }
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .wrapContentHeight(align = Alignment.Top)
                )
            }
        }
        val failure = submission as? ReplySubmissionState.Failed
        if (failure != null) {
            Text(
                stringResource(R.string.post_send_failed, failure.errorCode, failure.errorMessage),
                color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall,
                modifier = Modifier.padding(horizontal = 16.dp),
            )
            if (!inline && !newThread && context.appPreferences.postOrReplyWarning) {
                TextButton(onClick = ::launchOfficialApp, modifier = Modifier.padding(horizontal = 8.dp)) {
                    Text(stringResource(R.string.button_official_client_reply))
                }
            }
        }
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(
                onClick = { switchToPanel(EMOJI) },
                enabled = !isReplying,
                shapes = IconButtonDefaults.shapes(),
            ) {
                Icon(
                    imageVector = ImageVector.vectorResource(R.drawable.ms_emoji_emotions),
                    contentDescription = stringResource(id = R.string.insert_emotions),
                    modifier = Modifier.size(24.dp)
                )
            }
            IconButton(
                onClick = { if (selectedImageList.isEmpty()) chooseImages() else switchToPanel(IMAGE) },
                enabled = mediaReady && !copying && !isReplying,
                shapes = IconButtonDefaults.shapes(),
            ) {
                BadgedBox(
                    badge = {
                        if (selectedImageList.isNotEmpty()) {
                            Badge(
                                containerColor = MaterialTheme.colorScheme.primary,
                                contentColor = MaterialTheme.colorScheme.onPrimary,
                            ) {
                                Text(
                                    text = "${selectedImageList.size}",
                                    style = MaterialTheme.typography.bodySmall
                                )
                            }
                        }
                    }
                ) {
                    Icon(
                        imageVector = ImageVector.vectorResource(R.drawable.ms_image),
                        contentDescription = stringResource(id = R.string.insert_photo),
                        modifier = Modifier.size(24.dp)
                    )
                }
            }
            Spacer(modifier = Modifier.weight(1f))
            if (inline) {
                IconButton(onClick = onBack, enabled = !isReplying, shapes = IconButtonDefaults.shapes()) {
                    Icon(ImageVector.vectorResource(R.drawable.ms_close), stringResource(R.string.reply_close_composer))
                }
            }

            if (isReplying || copying) {
                LoadingIndicator(
                    modifier = Modifier.size(24.dp),
                    color = MaterialTheme.colorScheme.primary
                )
            } else if (failure != null) {
                Button(onClick = ::submit, enabled = canSend, shapes = ButtonDefaults.shapes()) { Text(stringResource(R.string.reply_retry)) }
            } else {
                FilledIconButton(
                    onClick = ::submit,
                    enabled = canSend,
                    shapes = IconButtonDefaults.shapes(),
                ) {
                    Icon(
                        imageVector = ImageVector.vectorResource(R.drawable.ms_send),
                        contentDescription = stringResource(if (newThread) R.string.send_post else R.string.send_reply),
                        modifier = Modifier.size(24.dp)
                    )
                }
            }
        }
        if (!inline) Spacer(
            modifier = Modifier
                .fillMaxWidth()
                .windowInsetsBottomHeight(WindowInsets.ime)
        )
        if (!isReplying && curKeyboardType != NONE) {
            Column(modifier = Modifier.height(panelHeight)) {
                when (curKeyboardType) {
                    EMOJI -> {
                        EmoticonPanel(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 8.dp),
                            onEmoticonClick = { emoticon ->
                                insertEmoticon("#(${emoticon.name})")
                            }
                        )
                    }

                    IMAGE -> {
                        ImagePanel(
                            selectedImages = selectedImageList,
                            onChooseImages = ::chooseImages,
                            onRemoveImage = {
                                if (!copying && !isReplying) {
                                    selectedImageList.getOrNull(it)?.let { uri -> ReplyDrafts.removeImage(draft, uri) }
                                    viewModel.send(ReplyUiIntent.RemoveImage(it))
                                }
                            },
                            isOriginImage = isOriginImage,
                            onIsOriginImageChange = {
                                ReplyDrafts.original(draft, it)
                                viewModel.send(ReplyUiIntent.ToggleIsOriginImage(it))
                            },
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(16.dp),
                        )
                    }

                    else -> {}
                }
            }
        } else if (closingPanel) {
            Spacer(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(panelHeight)
            )
        }
    }

    val editor = editTextView
    DisposableEffect(editor) {
        var focused = false
        val focus = Runnable {
            if (!focused && editor?.isAttachedToWindow == true && editor.hasWindowFocus() &&
                viewModel.uiState.value.replyPanelType == NONE
            ) {
                focused = true
                showKeyboard(context, editor)
            }
        }
        val listener = ViewTreeObserver.OnWindowFocusChangeListener { hasFocus ->
            if (hasFocus) focus.run()
        }
        editor?.viewTreeObserver?.addOnWindowFocusChangeListener(listener)
        editor?.post(focus)
        onDispose {
            editor?.removeCallbacks(focus)
            editor?.viewTreeObserver?.takeIf { it.isAlive }?.removeOnWindowFocusChangeListener(listener)
            if (editor?.hasFocus() == true) hideKeyboard(context, editor)
        }
    }

}

// TODO: 将软键盘状态相关逻辑抽离出来
@Destination
@Composable
fun ReplyPage(
    navigator: DestinationsNavigator,
    forumId: Long,
    forumName: String,
    threadId: Long,
    postId: Long? = null,
    subPostId: Long? = null,
    replyUserId: Long? = null,
    replyUserName: String? = null,
    replyUserPortrait: String? = null,
    tbs: String? = null,
    tbsAccountId: String? = null,
    newThread: Boolean = false,
    viewModel: ReplyViewModel = pageViewModel<ReplyViewModel>(key = "editor:${AccountUtil.LocalAccount.current?.uid}"),
) {
    val account = AccountUtil.LocalAccount.current
    if (account == null) {
        ReplyLoginPrompt(
            recipient = replyUserName,
            onLogin = { navigator.navigate(LoginPageDestination) },
            onBack = { navigator.navigateUp() },
            postingForum = forumName.takeIf { newThread },
        )
        return
    }
    key(account.uid) {
        Surface(modifier = Modifier.fillMaxSize()) {
            ReplyPageContent(
                viewModel = viewModel,
                onBack = { navigator.navigateUp() },
                forumId = forumId,
                forumName = forumName,
                threadId = threadId,
                postId = postId,
                subPostId = subPostId,
                replyUserId = replyUserId,
                replyUserName = replyUserName,
                replyUserPortrait = replyUserPortrait,
                tbs = tbs?.takeIf { it.isNotBlank() && tbsAccountId == account.uid } ?: account.tbs,
                accountId = account.uid,
                onThreadPublished = if (newThread) { id ->
                    navigator.navigateUp()
                    navigator.navigate(ThreadPageDestination(threadId = id, forumId = forumId))
                } else null,
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun ReplyLoginPrompt(
    recipient: String?,
    onLogin: () -> Unit,
    onBack: () -> Unit,
    postingForum: String? = null,
) {
    Surface(Modifier.fillMaxSize()) {
        Column {
            TopAppBar(
                title = {
                    Text(
                        when {
                            postingForum != null -> stringResource(R.string.title_post_in_forum, postingForum)
                            recipient.isNullOrBlank() -> stringResource(R.string.title_reply)
                            else -> stringResource(R.string.hint_reply, recipient)
                        },
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                },
                navigationIcon = { BackNavigationIcon(onBackPressed = onBack) },
            )
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Button(onClick = onLogin, shapes = ButtonDefaults.shapes()) {
                    Text(stringResource(if (postingForum == null) R.string.login_to_reply else R.string.login_to_post))
                }
            }
        }
    }
}

@Composable
private fun EmoticonPanel(
    modifier: Modifier = Modifier,
    onEmoticonClick: (Emoticon) -> Unit,
) {
    val emoticons = remember {
        EmoticonManager.getAllEmoticon()
            .filter { it.name.isNotEmpty() }
    }

    Column(
        modifier = modifier
    ) {
        LazyVerticalGrid(
            columns = GridCells.Adaptive(48.dp),
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 16.dp)
        ) {
            items(emoticons, key = { it.id }) { emoticon ->
                IconButton(onClick = { onEmoticonClick(emoticon) }, shapes = IconButtonDefaults.shapes()) {
                    Image(
                        painter = EmoticonManager.rememberEmoticonPainter(emoticon.id),
                        contentDescription = stringResource(R.string.emoticon, emoticon.name),
                        contentScale = ContentScale.Fit,
                        modifier = Modifier.size(32.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun ImagePanel(
    selectedImages: ImmutableList<String>,
    onChooseImages: () -> Unit,
    onRemoveImage: (Int) -> Unit,
    isOriginImage: Boolean,
    onIsOriginImageChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.Center
    ) {
        LazyRow(
            modifier = Modifier
                .fillMaxHeight(0.5f),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            itemsIndexed(selectedImages, key = { _, uri -> uri }) { index, imageUri ->
                Box {
                    AsyncImage(
                        imageUri = imageUri,
                        contentDescription = stringResource(id = R.string.desc_image),
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .fillMaxHeight()
                            .aspectRatio(1f)
                            .clip(MaterialTheme.shapes.medium)
                    )
                    FilledTonalIconButton(
                        onClick = { onRemoveImage(index) },
                        modifier = Modifier.align(Alignment.TopEnd).padding(4.dp).size(32.dp),
                        shapes = IconButtonDefaults.shapes(),
                    ) {
                        Icon(
                            imageVector = ImageVector.vectorResource(R.drawable.ms_close),
                            contentDescription = stringResource(id = R.string.desc_remove_image),
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }
            }
            if (selectedImages.size < MAX_POST_IMAGES) {
                item {
                    Surface(
                        onClick = onChooseImages,
                        modifier = Modifier.fillMaxHeight().aspectRatio(1f),
                        shape = MaterialTheme.shapes.medium,
                        color = MaterialTheme.colorScheme.surfaceContainer,
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(ImageVector.vectorResource(R.drawable.ms_add), stringResource(R.string.desc_add_image), Modifier.size(32.dp))
                        }
                    }
                }
            }
        }
        Row(
            modifier = Modifier
                .toggleable(value = isOriginImage, role = Role.Checkbox, onValueChange = onIsOriginImageChange)
                .padding(12.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Checkbox(checked = isOriginImage, onCheckedChange = null)
            Text(text = stringResource(id = R.string.origin_image))
        }
    }
}