package com.huanchengfly.tieba.post.ui.widgets.compose

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.datastore.preferences.core.stringPreferencesKey
import com.google.accompanist.drawablepainter.rememberDrawablePainter
import com.huanchengfly.tieba.post.collectPreferenceAsState
import com.huanchengfly.tieba.post.dataStore
import com.huanchengfly.tieba.post.utils.AppIconAppearance
import com.huanchengfly.tieba.post.utils.AppIconUtil
import com.huanchengfly.tieba.post.utils.LauncherIcons

private val appIconKey = stringPreferencesKey(AppIconUtil.PREF_KEY_APP_ICON)

@Composable
internal fun selectedAppIcon(): AppIconAppearance {
    val context = LocalContext.current
    val preference by context.dataStore.collectPreferenceAsState(appIconKey, LauncherIcons.DEFAULT_ICON)
    return AppIconAppearance.fromPreference(preference)
}

@Composable
internal fun appIconPainter(appearance: AppIconAppearance = selectedAppIcon()): androidx.compose.ui.graphics.painter.Painter {
    val context = LocalContext.current
    return rememberDrawablePainter(remember(context, appearance) { context.getDrawable(appearance.icon) })
}
