package com.huanchengfly.tieba.post.ui.page.settings

import android.app.Application
import android.view.View
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isEnabled
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import com.huanchengfly.tieba.post.App
import com.huanchengfly.tieba.post.R
import com.huanchengfly.tieba.post.ui.AppContextRule
import com.huanchengfly.tieba.post.ui.captureReviewImage
import com.huanchengfly.tieba.post.ui.common.theme.compose.TiebaLiteTheme
import com.huanchengfly.tieba.post.ui.page.settings.more.MoreSettingsPage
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
class MoreSettingsTest {
    @get:Rule(order = 0) val appContext = AppContextRule()
    @get:Rule(order = 1) val compose = createComposeRule()

    @Test fun settingSearchSupportsChinesePinyinAndInitials() {
        compose.setContent { TiebaLiteTheme { SettingsSearch(EmptyDestinationsNavigator) {} } }
        val field = compose.onNode(hasSetTextAction())
        for (term in listOf("浏览记录", "liulanjilu", "LLJL")) {
            field.performTextReplacement(term)
            compose.onNodeWithText(App.INSTANCE.getString(R.string.record_browsing_history)).assertIsDisplayed()
        }
        field.performTextReplacement("xfdbdhl")
        compose.onNodeWithText(App.INSTANCE.getString(R.string.title_floating_navigation_bar)).assertIsDisplayed()
    }

    @Test fun browserTabsAreEnabledWhenInternalBrowserIsTurnedOff() {
        lateinit var host: View
        compose.setContent {
            val view = LocalView.current
            SideEffect { host = view }
            TiebaLiteTheme { MoreSettingsPage(EmptyDestinationsNavigator) }
        }
        compose.onNodeWithText(App.INSTANCE.getString(R.string.title_use_webview)).assertIsDisplayed()
        val customTabs = compose.onNodeWithText(App.INSTANCE.getString(R.string.title_use_custom_tabs))
        customTabs.assertIsNotEnabled()
        compose.captureReviewImage(host, "settings-more-phone-audit.png")
        compose.onNodeWithText(App.INSTANCE.getString(R.string.title_use_webview)).performClick()
        compose.waitUntil(5_000) {
            compose.onAllNodes(hasText(App.INSTANCE.getString(R.string.title_use_custom_tabs)) and isEnabled())
                .fetchSemanticsNodes().isNotEmpty()
        }
    }
}
