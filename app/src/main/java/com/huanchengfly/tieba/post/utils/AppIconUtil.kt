package com.huanchengfly.tieba.post.utils

import android.app.Activity
import android.app.ActivityManager
import android.app.Notification
import android.app.NotificationManager
import android.content.ComponentName
import android.content.Context
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.drawable.Icon
import android.os.Build
import androidx.annotation.DrawableRes
import androidx.core.app.NotificationCompat
import androidx.core.graphics.drawable.toBitmap
import com.huanchengfly.tieba.post.App
import com.huanchengfly.tieba.post.R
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

internal enum class AppIconAppearance(
    val preference: String,
    val component: String,
    @DrawableRes val icon: Int,
    @DrawableRes val statusIcon: Int,
    val label: Int,
) {
    New(LauncherIcons.NEW_ICON, LauncherIcons.DEFAULT_LAUNCHER_ALIAS,
        R.mipmap.ic_launcher_new_round, R.drawable.ic_status_logo_new, R.string.app_icon_new),
    Inverted(LauncherIcons.NEW_ICON_INVERT, LauncherIcons.NEW_ICON_INVERT,
        R.mipmap.ic_launcher_new_invert_round, R.drawable.ic_status_logo_inverted, R.string.app_icon_inverted),
    Classic(LauncherIcons.OLD_ICON, LauncherIcons.PROJECT_LAUNCHER_ALIAS,
        R.mipmap.ic_launcher_classic_round, R.drawable.ic_status_logo_classic, R.string.app_icon_classic);

    fun bitmap(context: Context): Bitmap? = context.getDrawable(icon)?.toBitmap(96, 96)

    companion object {
        fun fromPreference(value: String?): AppIconAppearance =
            entries.firstOrNull { it.preference == value || it.component == value } ?: New
    }
}

object AppIconUtil {
    const val PREF_KEY_APP_ICON = "app_icon"

    private val context: Context
        get() = App.INSTANCE

    private val appPreferences: AppPreferencesUtils
        get() = context.appPreferences

    fun setIcon(icon: String = appPreferences.appIcon ?: LauncherIcons.NEW_ICON) {
        val newIcon = AppIconAppearance.fromPreference(icon).component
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

    internal fun notificationBranding(context: Context, builder: NotificationCompat.Builder) {
        val appearance = AppIconAppearance.fromPreference(context.appPreferences.appIcon)
        builder.setSmallIcon(appearance.statusIcon).setLargeIcon(appearance.bitmap(context))
    }

    internal fun updateActiveNotifications(context: Context, value: String) {
        val manager = context.getSystemService(NotificationManager::class.java) ?: return
        val appearance = AppIconAppearance.fromPreference(value)
        val active = manager.activeNotifications
        if (active.isEmpty()) return
        val largeIcon = appearance.bitmap(context)
        for (item in active) {
            val updated = Notification.Builder.recoverBuilder(context, item.notification)
                .setSmallIcon(Icon.createWithResource(context, appearance.statusIcon))
                .setLargeIcon(largeIcon)
                .setOnlyAlertOnce(true)
                .build()
            manager.notify(item.tag, item.id, updated)
        }
    }

    @Suppress("DEPRECATION")
    internal fun updateRecentTaskIcon(activity: Activity, appearance: AppIconAppearance) {
        val label = activity.getString(R.string.app_name)
        val description = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ActivityManager.TaskDescription.Builder().setLabel(label).setIcon(appearance.icon).build()
        } else {
            ActivityManager.TaskDescription(label, appearance.bitmap(activity))
        }
        activity.setTaskDescription(description)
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