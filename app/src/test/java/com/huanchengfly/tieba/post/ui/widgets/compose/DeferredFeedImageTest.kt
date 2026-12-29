package com.huanchengfly.tieba.post.ui.widgets.compose

import android.app.Application
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.unit.dp
import com.github.panpf.sketch.fetch.newResourceUri
import com.huanchengfly.tieba.post.R
import com.huanchengfly.tieba.post.ui.AppContextRule
import com.huanchengfly.tieba.post.ui.common.theme.compose.TiebaLiteTheme
import java.util.concurrent.atomic.AtomicReference
import kotlinx.coroutines.CompletableDeferred
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [28], application = Application::class, qualifiers = "zh-rCN-w411dp-h923dp-mdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class DeferredFeedImageTest {
    @get:Rule(order = 0) val app = AppContextRule()
    @get:Rule(order = 1) val compose = createComposeRule()

    @Test fun newFeedImageAppearingDuringScrollLoadsAfterRelease() {
        val release = CompletableDeferred<Unit>()
        var show by mutableStateOf(false)
        compose.setContent {
            TiebaLiteTheme {
                val list = rememberLazyListState()
                MyLazyColumn(state = list) {
                    item {
                        if (show) NetworkImage(
                            imageUri = newResourceUri(R.drawable.image_emoticon1),
                            contentDescription = "推荐配图",
                            modifier = Modifier.size(100.dp),
                            skipNetworkCheck = true,
                            contentScale = ContentScale.Crop,
                        )
                    }
                }
                LaunchedEffect(list) {
                    list.scroll {
                        show = true
                        release.await()
                    }
                }
            }
        }
        compose.onNodeWithContentDescription("推荐配图").assertDoesNotExist()
        // Sketch uses its own SupervisorJob. Robolectric otherwise only logs its
        // uncaught UI exception to stderr and the semantics assertion still passes.
        val failure = AtomicReference<Throwable>()
        val main = compose.runOnIdle { Thread.currentThread() }
        val previous = main.uncaughtExceptionHandler
        try {
            main.uncaughtExceptionHandler = Thread.UncaughtExceptionHandler { _, error ->
                failure.compareAndSet(null, error)
            }
            compose.runOnIdle { release.complete(Unit) }
            compose.onNodeWithContentDescription("推荐配图").assertIsDisplayed()
        } finally {
            main.uncaughtExceptionHandler = previous
        }
        failure.get()?.let { throw it }
    }
}
