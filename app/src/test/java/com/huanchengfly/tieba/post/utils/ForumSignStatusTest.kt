package com.huanchengfly.tieba.post.utils

import android.app.Application
import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.huanchengfly.tieba.post.services.OKSignService
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], application = Application::class)
class ForumSignStatusTest {
    private val context get() = ApplicationProvider.getApplicationContext<Context>()

    @Test fun serviceIntentUsesTheActualClassAfterApplicationIdChanged() {
        val intent = OKSignService.startIntent(context, "account")
        val component = requireNotNull(intent.component)
        assertEquals(context.packageName, component.packageName)
        assertEquals(OKSignService::class.java.name, component.className)
        assertFalse(context.packageManager.getServiceInfo(component, 0).exported)
    }

    @Test fun eachAccountKeepsConfirmedForumsAndPreviousDaysExpire() = runBlocking {
        ForumSignStatus.confirm(context, "account-1", setOf("51"))
        ForumSignStatus.confirm(context, "account-1", setOf("92"))
        ForumSignStatus.confirm(context, "account-2", setOf("38"))
        assertEquals(setOf("51", "92"), ForumSignStatus.signedForums(context, "account-1").first())
        assertEquals(setOf("38"), ForumSignStatus.signedForums(context, "account-2").first())
        assertEquals(emptySet<String>(), signedForumsOn(setOf("2026-12-02", "51"), "2026-12-03"))
    }
}
