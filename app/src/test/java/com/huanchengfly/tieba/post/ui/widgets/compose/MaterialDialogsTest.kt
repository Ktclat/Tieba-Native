package com.huanchengfly.tieba.post.ui.widgets.compose

import android.app.Application
import android.view.View
import androidx.compose.material3.Button
import androidx.compose.material3.Text
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.unit.Density
import com.huanchengfly.tieba.post.ui.captureReviewImage
import com.huanchengfly.tieba.post.ui.page.dialogs.CopyTextPageContent
import com.huanchengfly.tieba.post.ui.common.theme.compose.TiebaLiteTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [28], application = Application::class, qualifiers = "w320dp-h640dp")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class MaterialDialogsTest {
    @get:Rule val compose = createComposeRule()

    @Test fun editsAndCancelsWithoutConfirmingThenSubmitsANewDraft() {
        val saved = mutableListOf<String>()
        var cancelled = 0
        compose.setContent {
            val state = rememberDialogState()
            TiebaLiteTheme {
                Button(onClick = state::show) { Text("编辑") }
                PromptDialog(
                    dialogState = state,
                    initialValue = "旧签名",
                    title = { Text("编辑签名") },
                    confirmText = "保存",
                    cancelText = "取消",
                    onCancel = { cancelled++ },
                    onConfirm = { saved.add(it) },
                )
            }
        }
        compose.onNodeWithText("编辑").performClick()
        compose.onNode(hasSetTextAction()).performTextReplacement("临时输入")
        compose.onNodeWithText("取消").performClick()
        compose.onNodeWithText("编辑").performClick()
        compose.onNodeWithText("旧签名").assertIsDisplayed()
        compose.onNode(hasSetTextAction()).performTextReplacement("新签名")
        compose.onNodeWithText("保存").performClick()
        compose.runOnIdle {
            assertEquals(1, cancelled)
            assertEquals(listOf("新签名"), saved)
        }
    }

    @Test fun copyEditorSubmitsOnlyTheEditedText() {
        val copied = mutableListOf<String>()
        var closed = 0
        lateinit var host: View
        compose.setContent {
            host = LocalView.current
            TiebaLiteTheme {
                CopyTextPageContent("第一行\n要删除的内容", onCopy = { copied.add(it) }, onCancel = { closed++ })
            }
        }
        val editor = compose.onNode(hasSetTextAction())
        val copy = compose.onNodeWithText("复制全部")
        editor.performTextReplacement("")
        copy.assertIsNotEnabled()
        editor.performTextReplacement("第一行\n修改后的第二行")
        compose.captureReviewImage(host, "copy-editable.png")
        copy.performClick()
        compose.runOnIdle {
            assertEquals(listOf("第一行\n修改后的第二行"), copied)
            assertEquals(1, closed)
        }
    }

    @Test fun scheduledTimeUses24HourValuesAndShowsActionsAtLargeFont() {
        val saved = mutableListOf<String>()
        lateinit var dialogView: View
        compose.setContent {
            val state = rememberDialogState()
            val density = LocalDensity.current.density
            CompositionLocalProvider(LocalDensity provides Density(density, 1.3f)) {
                TiebaLiteTheme {
                    Button(onClick = state::show) { Text("定时签到") }
                    TimePickerDialog(
                        title = {
                            val view = LocalView.current
                            SideEffect { dialogView = view }
                            Text("定时签到")
                        },
                        currentTime = "12:07",
                        confirmText = "保存",
                        cancelText = "取消",
                        onConfirm = { saved.add(it) },
                        dialogState = state,
                    )
                }
            }
        }
        compose.onNodeWithText("定时签到").performClick()
        val hour = compose.onNode(hasText("12") and hasSetTextAction())
        val minute = compose.onNode(hasText("07") and SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.RadioButton))
        val cancel = compose.onNodeWithText("取消")
        val save = compose.onNodeWithText("保存")
        val dialog = compose.onNode(isDialog()).getUnclippedBoundsInRoot()
        for (control in listOf(hour, minute, cancel, save)) {
            val bounds = control.assertIsDisplayed().getUnclippedBoundsInRoot()
            assertTrue(bounds.left >= dialog.left && bounds.right <= dialog.right)
            assertTrue(bounds.top >= dialog.top && bounds.bottom <= dialog.bottom)
        }
        assertTrue(hour.getUnclippedBoundsInRoot().right <= minute.getUnclippedBoundsInRoot().left)
        compose.captureReviewImage(dialogView, "scheduled-time-320-large.png")
        minute.performClick()
        compose.onNode(hasText("07") and hasSetTextAction()).performTextReplacement("08")
        save.performClick()
        compose.runOnIdle { assertEquals(listOf("12:08"), saved) }
    }
}
