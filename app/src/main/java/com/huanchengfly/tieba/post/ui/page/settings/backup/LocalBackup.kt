package com.huanchengfly.tieba.post.ui.page.settings.backup

import android.content.Context
import android.net.Uri
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import com.huanchengfly.tieba.post.dataStore
import com.huanchengfly.tieba.post.ui.page.reply.ReplyDrafts
import com.huanchengfly.tieba.post.ui.page.settings.font.FontScaleSteps
import com.huanchengfly.tieba.post.utils.AccountUtil
import com.huanchengfly.tieba.post.utils.HistoryUtil
import com.huanchengfly.tieba.post.utils.LocalBlockRules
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
)

internal object LocalBackup {
    private const val FORMAT_VERSION = 1
    private const val MAX_BYTES = 8 * 1024 * 1024
    private val filterNames = listOf("local_block_regex_forum", "local_block_regex_user", "local_block_regex_comment")
    private val appearanceNames = listOf("theme", "dark_theme", "custom_primary_color", "image_load_type")
    private val optionNames = listOf(
        "follow_system_night", "useDynamicColorTheme", "hideMedia", "hideBlockedContent",
        "hideForumIntroAndStat", "homePageShowHistoryForum", "loadPictureWhenScroll",
    )
    private val fontKey = floatPreferencesKey("fontScale")

    suspend fun export(context: Context, uri: Uri, owner: String?) = withContext(Dispatchers.IO) {
        val preferences = context.dataStore.data.first()
        val backup = BackupContents(
            version = FORMAT_VERSION,
            filters = filterNames.mapNotNull { key -> preferences[stringPreferencesKey(key)]?.let { key to it } }.toMap(),
            appearance = appearanceNames.mapNotNull { key -> preferences[stringPreferencesKey(key)]?.let { key to it } }.toMap(),
            options = optionNames.mapNotNull { key -> preferences[booleanPreferencesKey(key)]?.let { key to it } }.toMap(),
            fontScale = preferences[fontKey],
            visits = HistoryUtil.exportVisits(),
            drafts = owner?.let { ReplyDrafts.snapshot(it) }.orEmpty(),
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
        require(backup.version == FORMAT_VERSION)
        require(backup.filters.keys.all { it in filterNames })
        require(backup.filters.values.all { LocalBlockRules.validate(it) == null })
        require(backup.appearance.keys.all { it in appearanceNames })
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

    suspend fun restore(context: Context, backup: BackupContents, owner: String?) {
        check(AccountUtil.getLoginInfo()?.uid == owner && (owner != null || backup.drafts.isEmpty()))
        withContext(Dispatchers.IO + NonCancellable) {
            HistoryUtil.importVisits(backup.visits)
            if (owner != null) ReplyDrafts.restore(owner, backup.drafts)
            context.dataStore.edit { preferences ->
                backup.filters.forEach { (name, rules) ->
                    val key = stringPreferencesKey(name)
                    val merged = (preferences[key].orEmpty().lineSequence() + rules.lineSequence())
                        .filter(String::isNotBlank).distinct().joinToString("\n")
                    if (merged.isNotBlank()) preferences[key] = merged
                }
                backup.appearance.forEach { (name, value) -> preferences[stringPreferencesKey(name)] = value }
                backup.options.forEach { (name, value) -> preferences[booleanPreferencesKey(name)] = value }
                backup.fontScale?.let { preferences[fontKey] = it }
            }
        }
    }
}
