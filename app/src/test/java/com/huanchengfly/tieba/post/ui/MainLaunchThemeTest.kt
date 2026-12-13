package com.huanchengfly.tieba.post.ui

import android.app.Application
import android.content.ComponentName
import android.content.Context
import android.content.pm.PackageManager
import android.content.res.Configuration
import android.graphics.Color
import android.graphics.drawable.AdaptiveIconDrawable
import android.graphics.drawable.ColorDrawable
import android.os.Build
import android.view.ContextThemeWrapper
import androidx.test.core.app.ApplicationProvider
import com.huanchengfly.tieba.post.R
import com.huanchengfly.tieba.post.utils.LauncherIcons
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [28, 35], application = Application::class)
class MainLaunchThemeTest {
    @Test fun splashHandsOffToAnOpaqueWindowWithTheSameDayOrNightSurface() {
        val app = ApplicationProvider.getApplicationContext<Context>()
        for (mode in listOf(Configuration.UI_MODE_NIGHT_NO, Configuration.UI_MODE_NIGHT_YES)) {
            val config = Configuration(app.resources.configuration).apply {
                uiMode = (uiMode and Configuration.UI_MODE_NIGHT_MASK.inv()) or mode
            }
            val context = app.createConfigurationContext(config)
            val splash = ContextThemeWrapper(context, R.style.Theme_Splash)
            val attrs = splash.obtainStyledAttributes(intArrayOf(
                androidx.core.splashscreen.R.attr.windowSplashScreenBackground,
                androidx.core.splashscreen.R.attr.postSplashScreenTheme,
                androidx.core.splashscreen.R.attr.windowSplashScreenAnimatedIcon,
            ))
            val launchColor = attrs.getColor(0, Color.TRANSPARENT)
            val hostStyle = attrs.getResourceId(1, 0)
            val splashIcon = attrs.getResourceId(2, 0)
            attrs.recycle()

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                // The system may use the icon of the active launcher alias.
                assertEquals(0, splashIcon)
            } else {
                assertEquals(R.drawable.ic_splash_logo, splashIcon)
            }

            assertEquals(255, Color.alpha(launchColor))
            assertNotEquals(Color.BLACK, launchColor)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                val platform = splash.obtainStyledAttributes(intArrayOf(
                    android.R.attr.windowSplashScreenBackground,
                    android.R.attr.windowSplashScreenBrandingImage,
                ))
                try {
                    assertEquals(launchColor, platform.getColor(0, Color.TRANSPARENT))
                    assertEquals(R.drawable.ic_splash_tieba_native, platform.getResourceId(1, 0))
                } finally {
                    platform.recycle()
                }
            }
            assertEquals(R.style.Theme_NewAppTheme, hostStyle)
            val host = ContextThemeWrapper(context, hostStyle)
            val window = host.obtainStyledAttributes(intArrayOf(
                android.R.attr.windowBackground, android.R.attr.windowIsTranslucent,
            ))
            try {
                assertFalse(window.getBoolean(1, true))
                assertEquals(launchColor, (window.getDrawable(0) as ColorDrawable).color)
            } finally {
                window.recycle()
            }
        }
    }

    @Test fun launcherEntriesUseTheNewAndClassicProjectIcons() {
        val app = ApplicationProvider.getApplicationContext<Context>()
        fun entryIcon(component: String): Int = app.packageManager.getActivityInfo(
            ComponentName(app, component), PackageManager.MATCH_DISABLED_COMPONENTS,
        ).icon

        assertEquals(R.mipmap.ic_launcher_new, entryIcon(LauncherIcons.DEFAULT_LAUNCHER_ALIAS))
        assertEquals(R.mipmap.ic_launcher_classic, entryIcon(LauncherIcons.PROJECT_LAUNCHER_ALIAS))

        val newIcon = app.getDrawable(R.mipmap.ic_launcher_new) as AdaptiveIconDrawable
        val classicIcon = app.getDrawable(R.mipmap.ic_launcher_classic) as AdaptiveIconDrawable
        assertEquals(Color.parseColor("#253DA8"), (newIcon.background as ColorDrawable).color)
        assertEquals(Color.parseColor("#DCE6FD"), (classicIcon.background as ColorDrawable).color)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            assertNotNull(newIcon.monochrome)
            assertNotNull((app.getDrawable(R.mipmap.ic_launcher_new_invert) as AdaptiveIconDrawable).monochrome)
        }
    }
}
