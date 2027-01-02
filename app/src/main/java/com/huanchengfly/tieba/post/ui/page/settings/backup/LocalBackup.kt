package com.huanchengfly.tieba.post.ui.page.settings.backup

import android.content.Context
import android.net.Uri
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import com.huanchengfly.tieba.post.dataStore
import com.huanchengfly.tieba.post.ui.page.main.groups.ForumGroup
import com.huanchengfly.tieba.post.ui.page.main.groups.ForumGroups
import com.huanchengfly.tieba.post.ui.page.reply.ReplyDrafts
import com.huanchengfly.tieba.post.ui.page.thread.HIDE_THREAD_TOP_ACTION
import com.huanchengfly.tieba.post.ui.page.settings.font.FontScaleSteps
import com.huanchengfly.tieba.post.utils.AccountUtil
import com.huanchengfly.tieba.post.ui.page.main.HideNavigationOnScrollKey
import com.huanchengfly.tieba.post.utils.RecordBrowsingHistoryKey
import com.huanchengfly.tieba.post.utils.HistoryUtil
import com.huanchengfly.tieba.post.utils.LocalBlockRules
import com.huanchengfly.tieba.post.utils.ThemeUtil
import java.io.ByteArrayOutputStream
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

@Serializable
internal data class BackupVisit(
    val title: String,
    val data: String,
    val type: Int,
    val timestamp: Long,
    val count: Int,
    val extras: String? = null,
    val avatar: String? = null,
    val username: String? = null,
)

@Serializable
internal data class BackupContents(
    val version: Int,
    val filters: Map<String, String> = emptyMap(),
    val appearance: Map<String, String> = emptyMap(),
    val options: Map<String, Boolean> = emptyMap(),
    val fontScale: Float? = null,
    val visits: List<BackupVisit> = emptyList(),
    val drafts: List<ReplyDrafts.Entry> = emptyList(),
    val forumGroups: List<ForumGroup> = emptyList(),
    val createdAt: Long? = null,
)

internal enum class BackupSection(val requiresAccount: Boolean = false) {
    Appearance, Filters, History, Drafts(true), Groups(true),
}

internal fun BackupContents.sections(): Set<BackupSection> = buildSet {
    if (appearance.isNotEmpty() || options.isNotEmpty() || fontScale != null) add(BackupSection.Appearance)
    if (filters.isNotEmpty()) add(BackupSection.Filters)
    if (visits.isNotEmpty()) add(BackupSection.History)
    if (drafts.isNotEmpty()) add(BackupSection.Drafts)
    if (forumGroups.isNotEmpty()) add(BackupSection.Groups)
}

internal object LocalBackup {
    private const val FORMAT_VERSION = 2
    private const val MAX_BYTES = 8 * 1024 * 1024
    private val filterNames = listOf("local_block_regex_forum", "local_block_regex_user", "local_block_regex_comment")
    private val appearanceNames = listOf(
        "imageCacheBudget", "oldPostDays", "hideReadDays", "default_sort_type", "theme", "dark_theme", "custom_primary_color", "image_load_type", ThemeUtil.KEY_ACCENT_PALETTE,
    )
    private val optionNames = listOf(
        "follow_system_night", "useDynamicColorTheme", "hideMedia", "hideBlockedContent",
        "hideForumIntroAndStat", "homePageShowHistoryForum", "loadPictureWhenScroll", HIDE_THREAD_TOP_ACTION,
        HideNavigationOnScrollKey.name, RecordBrowsingHistoryKey.name, "preloadGallery", "hideOldPosts", "dimVisited", "preferFresh", "foldReplies", "doubleTapLike",
    )
    private val fontKey = floatPreferencesKey("fontScale")

    suspend fun export(context: Context, uri: Uri, owner: String?, sections: Set<BackupSection> = BackupSection.entries.toSet()) = withContext(Dispatchers.IO) {
        require(sections.isNotEmpty())
        val preferences = context.dataStore.data.first()
        val appearance = BackupSection.Appearance in sections
        val backup = BackupContents(
            version = FORMAT_VERSION,
            createdAt = System.currentTimeMillis(),
            filters = filterNames.filter { BackupSection.Filters in sections }.mapNotNull { key -> preferences[stringPreferencesKey(key)]?.let { key to it } }.toMap(),
            appearance = appearanceNames.filter { appearance }.mapNotNull { key -> preferences[stringPreferencesKey(key)]?.let { key to it } }.toMap(),
            options = optionNames.filter { appearance }.mapNotNull { key -> preferences[booleanPreferencesKey(key)]?.let { key to it } }.toMap(),
            fontScale = preferences[fontKey].takeIf { appearance },
            visits = if (BackupSection.History in sections) HistoryUtil.exportVisits(HistoryUtil.owner(owner)) else emptyList(),
            drafts = owner?.takeIf { BackupSection.Drafts in sections }?.let { ReplyDrafts.snapshot(it) }.orEmpty(),
            forumGroups = owner?.takeIf { BackupSection.Groups in sections }?.let { ForumGroups.snapshot(preferences, it) }.orEmpty(),
        )
        val bytes = Json.encodeToString(BackupContents.serializer(), backup).encodeToByteArray()
        require(bytes.size <= MAX_BYTES)
        check(AccountUtil.getLoginInfo()?.uid == owner)
        requireNotNull(context.contentResolver.openOutputStream(uri, "wt")).use { it.write(bytes) }
    }

    suspend fun read(context: Context, uri: Uri): BackupContents = withContext(Dispatchers.IO) {
        val bytes = requireNotNull(context.contentResolver.openInputStream(uri)).use { input ->
            val output = ByteArrayOutputStream()
            val buffer = ByteArray(8192)
            var size: Int
            while (input.read(buffer).also { size = it } != -1) {
                require(output.size() + size <= MAX_BYTES)
                output.write(buffer, 0, size)
            }
            output.toByteArray()
        }
        decode(bytes.decodeToString())
    }

    internal fun decode(text: String): BackupContents = Json.decodeFromString<BackupContents>(text).also { backup ->
        require(backup.version in 1..FORMAT_VERSION)
        require(backup.createdAt == null || backup.createdAt > 0)
        val validatedGroups = mutableListOf<ForumGroup>()
        backup.forumGroups.forEach { group ->
            require(ForumGroups.validName(group.name, null, validatedGroups))
            require(group.forums.all { it.id > 0 && it.name.isNotBlank() })
            validatedGroups += group
        }
        require(backup.filters.keys.all { it in filterNames })
        require(backup.filters.values.all { LocalBlockRules.validate(it) == null })
        require(backup.appearance.keys.all { it in appearanceNames })
        backup.appearance["oldPostDays"]?.let { require(it in setOf("0", "30", "90", "180", "365")) }
        backup.appearance["hideReadDays"]?.let { require(it in setOf("0", "1", "7", "30")) }
        backup.appearance["default_sort_type"]?.let { require(it in setOf("0", "1", "2", "3")) }
        backup.appearance["imageCacheBudget"]?.let { require(it in setOf("0", "128", "256", "512", "1024")) }
        require(backup.options.keys.all { it in optionNames })
        require(backup.appearance["image_load_type"]?.toIntOrNull() != null || "image_load_type" !in backup.appearance)
        require(backup.fontScale == null || backup.fontScale in FontScaleSteps.MIN..FontScaleSteps.MAX)
        require(backup.visits.all {
            it.timestamp >= 0 && it.count in 1 until Int.MAX_VALUE && when (it.type) {
                HistoryUtil.TYPE_FORUM -> it.data.isNotBlank()
                HistoryUtil.TYPE_THREAD -> (it.data.toLongOrNull() ?: 0) > 0
                else -> false
            }
        })
        require(backup.drafts.all(ReplyDrafts::isValidEntry))
    }

    suspend fun restore(context: Context, backup: BackupContents, owner: String?, sections: Set<BackupSection>) {
        check(AccountUtil.getLoginInfo()?.uid == owner)
        require(sections.isNotEmpty() && backup.sections().containsAll(sections))
        require(owner != null || sections.none { it.requiresAccount })
        withContext(Dispatchers.IO + NonCancellable) {
            if (BackupSection.History in sections) HistoryUtil.importVisits(backup.visits, HistoryUtil.owner(owner))
            if (BackupSection.Drafts in sections && owner != null) ReplyDrafts.restore(owner, backup.drafts)
            val restored = context.dataStore.edit { preferences ->
                if (BackupSection.Filters in sections) backup.filters.forEach { (name, rules) ->
                    val key = stringPreferencesKey(name)
                    val merged = (preferences[key].orEmpty().lineSequence() + rules.lineSequence())
                        .filter(String::isNotBlank).distinct().joinToString("\n")
                    if (merged.isNotBlank()) preferences[key] = merged
                }
                if (BackupSection.Appearance in sections) {
                    val hasBackground = !preferences[stringPreferencesKey(ThemeUtil.KEY_TRANSLUCENT_THEME_BACKGROUND_PATH)].isNullOrBlank()
                    backup.appearance.forEach { (name, value) ->
                        val restoredValue = if (name == ThemeUtil.KEY_THEME && ThemeUtil.isTranslucentTheme(value) && !hasBackground) {
                            backup.appearance[ThemeUtil.KEY_ACCENT_PALETTE] ?: ThemeUtil.THEME_DEFAULT
                        } else value
                        preferences[stringPreferencesKey(name)] = restoredValue
                    }
                    backup.options.forEach { (name, value) -> preferences[booleanPreferencesKey(name)] = value }
                    backup.fontScale?.let { preferences[fontKey] = it }
                }
                if (BackupSection.Groups in sections && owner != null) {
                    ForumGroups.mergeBackup(preferences, owner, backup.forumGroups)
                }
            }
            if (BackupSection.Appearance in sections) backup.appearance["imageCacheBudget"]?.toIntOrNull()?.let {
                context.getSharedPreferences("image-storage", 0).edit().putInt("limitMB", it).apply()
            }
            if (BackupSection.Appearance in sections && ThemeUtil.KEY_THEME in backup.appearance) {
                restored[stringPreferencesKey(ThemeUtil.KEY_THEME)]?.let { theme ->
                    withContext(Dispatchers.Main.immediate) { ThemeUtil.themeState.value = theme }
                }
            }
        }
    }
}
