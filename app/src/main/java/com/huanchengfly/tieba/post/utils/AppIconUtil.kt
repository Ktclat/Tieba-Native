package com.huanchengfly.tieba.post.utils

import android.content.ComponentName
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import com.huanchengfly.tieba.post.App
import kotlinx.collections.immutable.persistentListOf


object LauncherIcons {
    const val NEW_ICON = "com.huanchengfly.tieba.post.MainActivityV2"
    const val DEFAULT_LAUNCHER_ALIAS = "com.huanchengfly.tieba.post.MainActivityIconDefault"
    const val NEW_ICON_THEMED = "com.huanchengfly.tieba.post.MainActivityIconThemed"
    const val NEW_ICON_INVERT = "com.huanchengfly.tieba.post.MainActivityIconInvert"
    const val OLD_ICON = "com.huanchengfly.tieba.post.MainActivityIconOld"
    private const val PREVIOUS_PROJECT_LAUNCHER_ALIAS = "com.huanchengfly.tieba.post.MainActivityIconProject"
    const val PROJECT_LAUNCHER_ALIAS = "com.huanchengfly.tieba.post.MainActivityIconNativeClassic"

    const val DEFAULT_ICON = NEW_ICON

    val ICONS = persistentListOf(
        DEFAULT_LAUNCHER_ALIAS, NEW_ICON_THEMED, NEW_ICON_INVERT, OLD_ICON,
        PREVIOUS_PROJECT_LAUNCHER_ALIAS, PROJECT_LAUNCHER_ALIAS,
    )

    const val OLD_LAUNCHER_ICON = "com.huanchengfly.tieba.post.activities.MainActivity"
}

object AppIconUtil {
    const val PREF_KEY_APP_ICON = "app_icon"

    private val context: Context
        get() = App.INSTANCE

    private val appPreferences: AppPreferencesUtils
        get() = context.appPreferences

    fun setIcon(icon: String = appPreferences.appIcon ?: LauncherIcons.NEW_ICON) {
        val newIcon = when (icon) {
            // Preserve the saved choice and let the launcher load it under the new component name.
            LauncherIcons.OLD_ICON -> LauncherIcons.PROJECT_LAUNCHER_ALIAS
            LauncherIcons.NEW_ICON_INVERT -> icon
            else -> LauncherIcons.DEFAULT_LAUNCHER_ALIAS
        }
        val manager = context.packageManager
        val target = ComponentName(context, newIcon)
        // Upgrades may have disabled the real activity when it also acted as the default launcher.
        val activity = ComponentName(context, LauncherIcons.NEW_ICON)
        val restoreActivity = manager.getComponentEnabledSetting(activity) == PackageManager.COMPONENT_ENABLED_STATE_DISABLED
        val others = (LauncherIcons.ICONS + LauncherIcons.OLD_LAUNCHER_ICON)
            .filterNot { it == newIcon }.map { ComponentName(context, it) }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val enabled = if (restoreActivity) listOf(activity, target) else listOf(target)
            val desired = enabled.map { it to PackageManager.COMPONENT_ENABLED_STATE_ENABLED } +
                others.map { it to PackageManager.COMPONENT_ENABLED_STATE_DISABLED }
            val changes = desired.filter { (component, state) -> manager.getComponentEnabledSetting(component) != state }
                .map { (component, state) ->
                    PackageManager.ComponentEnabledSetting(component, state, PackageManager.DONT_KILL_APP)
                }
            if (changes.isNotEmpty()) manager.setComponentEnabledSettings(changes)
        } else {
            if (restoreActivity) manager.enableComponent(activity)
            manager.enableComponent(target)
            others.forEach { manager.disableComponent(it) }
        }
    }

    /**
     * 启用组件
     *
     * @param componentName 组件名
     */
    fun PackageManager.enableComponent(componentName: ComponentName) {
        setComponentEnabledSetting(
            componentName,
            PackageManager.COMPONENT_ENABLED_STATE_ENABLED,
            PackageManager.DONT_KILL_APP
        )
    }

    /**
     * 禁用组件
     *
     * @param componentName 组件名
     */
    fun PackageManager.disableComponent(componentName: ComponentName) {
        setComponentEnabledSetting(
            componentName,
            PackageManager.COMPONENT_ENABLED_STATE_DISABLED,
            PackageManager.DONT_KILL_APP
        )
    }
}