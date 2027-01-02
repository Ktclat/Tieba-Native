@file:OptIn(androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class)

package com.huanchengfly.tieba.post.ui.page.photoview

import android.content.ClipData
import android.content.Intent
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.Checkbox
import androidx.compose.material3.TextButton
import com.github.panpf.sketch.request.DownloadRequest
import com.github.panpf.sketch.request.execute
import com.huanchengfly.tieba.post.utils.NetworkUtil
import com.huanchengfly.tieba.post.ui.common.theme.compose.LocalDisplayPreferences
import androidx.compose.ui.platform.LocalContext
import com.github.panpf.sketch.compose.AsyncImage
import com.github.panpf.sketch.request.Depth
import com.github.panpf.sketch.request.DisplayRequest
import android.view.MotionEvent
import androidx.activity.viewModels
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerState
import androidx.compose.material3.CircularWavyProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.res.vectorResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.createSavedStateHandle
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.github.panpf.sketch.compose.rememberAsyncImageState
import com.github.panpf.sketch.request.LoadState
import com.github.panpf.zoomimage.SketchZoomAsyncImage
import com.google.accompanist.systemuicontroller.SystemUiController
import com.huanchengfly.tieba.post.R
import com.huanchengfly.tieba.post.arch.BaseComposeActivityWithParcelable
import com.huanchengfly.tieba.post.models.PhotoViewData
import com.huanchengfly.tieba.post.toastShort
import com.huanchengfly.tieba.post.utils.ImageUtil
import kotlin.math.roundToInt
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

@Composable
private fun ViewPhoto(
    imageUri: String,
    previewUri: String?,
    modifier: Modifier = Modifier,
    onTap: (offset: Offset) -> Unit = {},
) {
    Box(
        modifier = modifier,
        contentAlignment = Alignment.Center
    ) {
        var attempt by remember(imageUri) { androidx.compose.runtime.mutableIntStateOf(0) }
        val state = androidx.compose.runtime.key(imageUri, attempt) { rememberAsyncImageState() }
        val progress by remember(state) {
            derivedStateOf {
                state.progress?.let { transfer ->
                    if (transfer.totalLength > 0) (transfer.completedLength.toFloat() / transfer.totalLength).coerceIn(0f, 1f)
                    else null
                }
            }
        }
        val showProgress by remember(state) {
            derivedStateOf {
                state.loadState is LoadState.Started
            }
        }
        var slow by remember(state) { mutableStateOf(false) }
        LaunchedEffect(state, showProgress) {
            slow = false
            if (showProgress) {
                kotlinx.coroutines.delay(250)
                slow = true
            }
        }
        if (!previewUri.isNullOrBlank() && previewUri != imageUri &&
            state.loadState !is LoadState.Success) {
            val context = LocalContext.current
            val preview = remember(previewUri) {
                DisplayRequest(context, previewUri) { depth(Depth.LOCAL) }
            }
            AsyncImage(request = preview, contentDescription = null, modifier = Modifier.fillMaxSize())
        }
        SketchZoomAsyncImage(
            imageUri = imageUri,
            contentDescription = null,
            modifier = Modifier.fillMaxSize(),
            onTap = onTap,
            imageState = state,
        )
        if (state.loadState is LoadState.Error) {
            androidx.compose.material3.FilledTonalButton(onClick = { attempt++ }) { Text("重新加载原图") }
        }
        if (showProgress && slow) {
            Surface(
                shape = MaterialTheme.shapes.extraLarge,
                color = MaterialTheme.colorScheme.surfaceContainer,
            ) {
                Box(Modifier.padding(8.dp), contentAlignment = Alignment.Center) {
                    val fraction = progress
                    if (fraction == null) {
                        LoadingIndicator()
                    } else {
                        CircularWavyProgressIndicator(progress = { fraction }, modifier = Modifier.size(56.dp))
                        Text(text = "${(fraction * 100).roundToInt()}%", style = MaterialTheme.typography.labelSmall)
                    }
                }
            }
        }
    }
}

@Composable
internal fun PhotoActionBar(
    item: PhotoViewItem,
    total: Int,
    shareEnabled: Boolean,
    saveEnabled: Boolean,
    onShare: (String) -> Unit,
    onSave: (String) -> Unit,
    onDetails: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    // A dark media overlay stays legible on both letterboxing and a full-bleed photo.
    // Apply the insets outside the surface; they must never enlarge its painted background.
    Surface(
        modifier = modifier,
        shape = MaterialTheme.shapes.extraLarge,
        color = Color(0xD92A2A2C),
        contentColor = Color.White,
    ) {
        Row(
            modifier = Modifier.height(48.dp).padding(horizontal = 4.dp),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (onDetails != null) {
                androidx.compose.material3.TextButton(onClick = onDetails) {
                    Text(if (total > 1) "${item.overallIndex} / $total" else "详情", color = Color.White)
                }
            } else if (total > 1) {
                Text(
                    text = "${item.overallIndex} / $total",
                    modifier = Modifier.padding(start = 12.dp, end = 8.dp),
                    style = MaterialTheme.typography.labelMedium,
                )
            }
            IconButton(
                onClick = { onShare(item.originUrl) },
                modifier = Modifier.size(48.dp),
                enabled = shareEnabled,
                shapes = IconButtonDefaults.shapes(),
            ) {
                Icon(ImageVector.vectorResource(R.drawable.ms_share), stringResource(R.string.title_share_pic), Modifier.size(20.dp))
            }
            IconButton(
                onClick = { onSave(item.originUrl) },
                modifier = Modifier.size(48.dp),
                enabled = saveEnabled,
                shapes = IconButtonDefaults.shapes(),
            ) {
                Icon(ImageVector.vectorResource(R.drawable.ms_download), stringResource(R.string.desc_download_pic), Modifier.size(20.dp))
            }
        }
    }
}

class PhotoViewActivity : BaseComposeActivityWithParcelable<PhotoViewData>() {
    private val viewModel: PhotoViewViewModel by viewModels {
        viewModelFactory { initializer { PhotoViewViewModel(checkNotNull(data), createSavedStateHandle()) } }
    }

    override val dataExtraKey: String = EXTRA_PHOTO_VIEW_DATA

    @Composable
    override fun Content(data: PhotoViewData) {
        val state by viewModel.uiState.collectAsState()
        val items = state.data
        val scope = rememberCoroutineScope()
        var details by remember { mutableStateOf<PhotoViewItem?>(null) }
        var batch by remember { mutableStateOf<List<String>>(emptyList()) }
        var completed by remember { mutableStateOf(0) }
        var sharing by remember { mutableStateOf(false) }
        var saving by remember { mutableStateOf(false) }

        var selection by remember { mutableStateOf<PhotoViewUiState?>(null) }
        selection?.let { snapshot ->
            GallerySelection(snapshot, viewModel, { selection = null }) { urls ->
                selection = null
                batch = urls
            }
        }
        details?.let { selected ->
            androidx.compose.material3.AlertDialog(
                onDismissRequest = { details = null },
                title = { Text("图片详情") },
                text = {
                    val info = listOfNotNull(
                        "第 ${selected.overallIndex} 张 · 已加载 ${items.size} 张",
                        selected.picId.takeIf { it.isNotBlank() }?.let { "图片 ID  $it" },
                        selected.postId?.takeIf { it > 0 }?.let { "来源帖子  $it" },
                        if (state.totalAmount > 1) "可选取图片或加载全帖图片列表，确认后才下载原图。" else null,
                    )
                    Text(info.joinToString("\n"))
                },
                confirmButton = {
                    if (state.totalAmount > 1) TextButton(
                        enabled = !saving,
                        onClick = { details = null; selection = state }
                    ) { Text("批量保存") }
                },
                dismissButton = { androidx.compose.material3.TextButton(onClick = { details = null }) { Text("关闭") } },
            )
        }
        if (batch.isNotEmpty()) {
            LaunchedEffect(batch) {
                var saved = 0
                completed = 0
                try {
                    for (url in batch) {
                        try {
                            if (ImageUtil.savePhoto(this@PhotoViewActivity, url) == null) break
                            saved++
                        } catch (e: CancellationException) { throw e }
                        catch (_: java.io.IOException) { /* Continue with the remaining pictures. */ }
                        completed++
                    }
                    android.widget.Toast.makeText(this@PhotoViewActivity, "已保存 $saved / ${batch.size} 张", android.widget.Toast.LENGTH_SHORT).show()
                } catch (e: CancellationException) { throw e }
                catch (_: Exception) { toastShort(R.string.toast_photo_save_failed) }
                finally { batch = emptyList() }
            }
            androidx.compose.material3.AlertDialog(
                onDismissRequest = { batch = emptyList() },
                title = { Text("保存原图  $completed / ${batch.size}") },
                confirmButton = { androidx.compose.material3.TextButton(onClick = { batch = emptyList() }) { Text("停止") } },
            )
        }

        Surface(modifier = Modifier.fillMaxSize(), color = Color.Black) {
            if (items.isEmpty()) return@Surface
            val count by rememberUpdatedState(items.size)
            val pager = remember(viewModel) {
                PagerState(currentPage = viewModel.initialPage().coerceIn(items.indices)) { count }
            }
            val current by remember(pager, items) {
                derivedStateOf {
                    val page = pager.currentPage
                    val atIndex = items.getOrNull(page)
                    // A previous page may have arrived before the pager remeasures its anchor.
                    val displayedKey = pager.layoutInfo.visiblePagesInfo.firstOrNull { it.index == page }?.key
                    if (displayedKey == null || atIndex?.pageKey == displayedKey) atIndex
                    else items.firstOrNull { it.pageKey == displayedKey }
                }
            }
            LaunchedEffect(current, items.size, state.loadPicPageData, pager.isScrollInProgress) {
                if (!pager.isScrollInProgress) current?.let { page ->
                    viewModel.onViewed(page)
                    viewModel.loadAdjacent(page)
                }
            }

            val preload = LocalDisplayPreferences.current.preloadGallery
            LaunchedEffect(preload, current?.pageKey, pager.isScrollInProgress, items.size) {
                if (!preload || pager.isScrollInProgress) return@LaunchedEffect
                kotlinx.coroutines.delay(450)
                val index = items.indexOfFirst { it.pageKey == current?.pageKey }
                if (index < 0) return@LaunchedEffect
                for (adjacent in listOf(index + 1, index - 1)) {
                    val url = items.getOrNull(adjacent)?.originUrl ?: continue
                    if (!url.startsWith("https://") || !NetworkUtil.isWifiConnected(this@PhotoViewActivity)) continue
                    try {
                        DownloadRequest(this@PhotoViewActivity, url).execute()
                    } catch (e: CancellationException) { throw e }
                    catch (_: java.io.IOException) { break }
                }
            }
            Box(Modifier.fillMaxSize()) {
                HorizontalPager(state = pager, key = { items[it].pageKey }) { index ->
                    val picture = items[index]
                    // Keep the previous source visible while the remote gallery resolves a larger original.
                    val initialUri = remember(picture.pageKey) { picture.originUrl }
                    val launchPreview = initialUri.takeIf { it != picture.originUrl }
                        ?: intent.getStringExtra(EXTRA_PREVIEW)?.takeIf {
                            picture.pageKey == -(data.index + 1) && picture.picId == data.picItems.getOrNull(data.index)?.picId
                        }
                    ViewPhoto(
                        imageUri = picture.originUrl,
                        previewUri = launchPreview ?: picture.url,
                        modifier = Modifier.fillMaxSize(),
                        onTap = { finish() },
                    )
                }
                current?.let { item ->
                    PhotoActionBar(
                        item = item,
                        total = state.totalAmount,
                        shareEnabled = !sharing && !pager.isScrollInProgress,
                        saveEnabled = !saving && !pager.isScrollInProgress,
                        onDetails = { details = item },
                        onShare = { url ->
                            if (!sharing) {
                                sharing = true
                                scope.launch {
                                    try {
                                        toastShort(R.string.toast_preparing_share_pic)
                                        val uri = ImageUtil.preparePhotoShare(this@PhotoViewActivity, url)
                                        val send = Intent(Intent.ACTION_SEND).apply {
                                            type = contentResolver.getType(uri) ?: "image/*"
                                            putExtra(Intent.EXTRA_STREAM, uri)
                                            clipData = ClipData.newRawUri(null, uri)
                                            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                        }
                                        startActivity(Intent.createChooser(send, getString(R.string.title_share_pic)))
                                    } catch (cancelled: CancellationException) {
                                        throw cancelled
                                    } catch (_: Exception) {
                                        toastShort(R.string.toast_photo_share_failed)
                                    } finally {
                                        sharing = false
                                    }
                                }
                            }
                        },
                        onSave = { url ->
                            if (!saving) {
                                saving = true
                                scope.launch {
                                    try {
                                        ImageUtil.savePhoto(this@PhotoViewActivity, url)?.let { path ->
                                            toastShort(R.string.toast_photo_saved, path)
                                        }
                                    } catch (cancelled: CancellationException) {
                                        throw cancelled
                                    } catch (_: Exception) {
                                        toastShort(R.string.toast_photo_save_failed)
                                    } finally {
                                        saving = false
                                    }
                                }
                            }
                        },
                        modifier = Modifier.align(Alignment.BottomCenter).navigationBarsPadding().padding(bottom = 12.dp),
                    )
                }
            }
        }
    }

    override fun onCreateContent(systemUiController: SystemUiController) {
        com.huanchengfly.tieba.post.utils.LocalCrashes.recordScreen("PhotoViewActivity")
        systemUiController.isSystemBarsVisible = false
    }

    override fun dispatchTouchEvent(ev: MotionEvent): Boolean {
        return try {
            super.dispatchTouchEvent(ev)
        } catch (e: RuntimeException) {
            e.printStackTrace()
            true
        }
    }

    companion object {
        const val EXTRA_PREVIEW = "photo_preview"
        const val EXTRA_PHOTO_VIEW_DATA = "photo_view_data"
    }
}

@Composable
private fun GallerySelection(
    snapshot: PhotoViewUiState,
    viewModel: PhotoViewViewModel,
    close: () -> Unit,
    save: (List<String>) -> Unit,
) {
    var photos by remember { mutableStateOf<List<PhotoViewItem>>(snapshot.data) }
    var excluded by remember { mutableStateOf(emptySet<String>()) }
    var loading by remember { mutableStateOf(false) }
    var incomplete by remember { mutableStateOf(false) }
    val urls = remember(photos) { batchPhotoUrls(photos) }
    val selected = remember(urls, excluded) { urls.filterNot(excluded::contains) }
    if (loading) LaunchedEffect(snapshot) {
        try {
            viewModel.enumeratePhotos(snapshot) { photos = it }
        } catch (e: CancellationException) { throw e }
        catch (_: Exception) { /* The partial selection remains usable. */ }
        finally {
            incomplete = photos.size < snapshot.totalAmount
            loading = false
        }
    }
    androidx.compose.material3.AlertDialog(
        onDismissRequest = close,
        title = { Text("批量保存原图") },
        text = {
            Column {
                Text("已获取 ${photos.size} / ${snapshot.totalAmount} 张，重复地址只保存一次")
                if (loading) androidx.compose.material3.LinearProgressIndicator()
                if (incomplete) Text("部分图片暂不可用，可重试或只保存已获取的图片。")
                if (!loading && photos.size < snapshot.totalAmount && snapshot.loadPicPageData != null) {
                    TextButton(onClick = { loading = true }) { Text(if (incomplete) "重新加载" else "加载全帖图片列表") }
                }
                TextButton(enabled = !loading, onClick = {
                    excluded = if (selected.isEmpty()) emptySet() else urls.toSet()
                }) { Text(if (selected.isEmpty()) "全选" else "清空选择") }
                LazyColumn(Modifier.heightIn(max = 260.dp)) {
                    items(photos, key = { it.overallIndex }) { picture ->
                        val url = picture.originUrl
                        val checked = url !in excluded
                        Row(Modifier.fillMaxWidth().toggleable(checked, enabled = !loading) {
                            excluded = if (it) excluded - url else excluded + url
                        }, verticalAlignment = Alignment.CenterVertically) {
                            Checkbox(checked, onCheckedChange = null, modifier = Modifier.padding(12.dp))
                            Text("第 ${picture.overallIndex} 张")
                        }
                    }
                }
            }
        },
        confirmButton = { TextButton(enabled = !loading && selected.isNotEmpty(),
            onClick = { save(selected) }) { Text("保存 ${selected.size} 张") } },
        dismissButton = { TextButton(onClick = close) { Text(if (loading) "停止并关闭" else "取消") } },
    )
}
