package com.huanchengfly.tieba.post.ui.page.main.explore.personalized

import androidx.compose.ui.test.swipeDown
import androidx.compose.ui.test.onRoot
import com.huanchengfly.tieba.post.api.models.protos.ThreadInfo
import com.huanchengfly.tieba.post.ui.models.ThreadItemData
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.test.performTouchInput
import android.app.Application
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import com.huanchengfly.tieba.post.arch.wrapImmutable
import com.huanchengfly.tieba.post.ui.AppContextRule
import com.huanchengfly.tieba.post.ui.common.theme.compose.TiebaLiteTheme
import com.huanchengfly.tieba.post.ui.page.ProvideNavigator
import com.ramcosta.composedestinations.navigation.EmptyDestinationsNavigator
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [28], application = Application::class, qualifiers = "zh-rCN-w411dp-h923dp-mdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class PersonalizedPullTest {
    @get:Rule(order = 0) val app = AppContextRule()
    @get:Rule(order = 1) val compose = createComposeRule()

    @Test fun repeatedPullsShowNewestRecommendation() {
        fun page(batch: Int) = PersonalizedPartialChange.Refresh.Success((1..12).map { index ->
            val id = batch * 10L + index
            ThreadItemData(
                ThreadInfo(id = id, title = "推荐帖子 $id").wrapImmutable(),
                blocked = false, hidden = false,
            )
        })
        var state by mutableStateOf(page(0).reduce(PersonalizedUiState()))
        var batch = 0
        compose.setContent {
            TiebaLiteTheme {
                ProvideNavigator(EmptyDestinationsNavigator) {
                    PersonalizedFeed(state, androidx.compose.foundation.lazy.rememberLazyListState()) { intent ->
                        if (intent == PersonalizedUiIntent.Refresh) {
                            state = page(++batch).reduce(PersonalizedPartialChange.Refresh.Start.reduce(state))
                        }
                    }
                }
            }
        }
        repeat(12) { index ->
            compose.onRoot().performTouchInput { swipeDown(startY = height * .2f, endY = height * .85f) }
            compose.waitForIdle()
            compose.onNodeWithText("推荐帖子 ${(index + 1) * 10 + 1}").assertIsDisplayed()
        }
    }
}
