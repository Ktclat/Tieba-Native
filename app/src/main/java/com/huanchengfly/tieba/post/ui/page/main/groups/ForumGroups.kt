package com.huanchengfly.tieba.post.ui.page.main.groups

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.datastore.preferences.core.MutablePreferences
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.huanchengfly.tieba.post.dataStore
import java.util.UUID
import kotlinx.coroutines.flow.map
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

@Serializable
internal data class GroupForum(val id: Long, val name: String)

@Serializable
internal data class ForumGroup(
    val id: String,
    val name: String,
    val forums: List<GroupForum> = emptyList(),
)

internal object ForumGroups {
    const val MAX_NAME_LENGTH = 24

    private fun preference(accountId: String) = stringPreferencesKey("forumGroups.$accountId")

    private fun decode(value: String): List<ForumGroup> =
        runCatching { Json.decodeFromString<List<ForumGroup>>(value) }.getOrDefault(emptyList())

    fun snapshot(preferences: Preferences, accountId: String): List<ForumGroup> =
        decode(preferences[preference(accountId)].orEmpty())

    fun mergeBackup(preferences: MutablePreferences, accountId: String, incoming: List<ForumGroup>) {
        if (incoming.isEmpty()) return
        val groups = snapshot(preferences, accountId).toMutableList()
        incoming.forEach { group ->
            val name = group.name.trim()
            if (validName(name, null, groups)) {
                groups.add(group.copy(id = UUID.randomUUID().toString(), name = name, forums = group.forums.distinctBy { it.id }))
            }
        }
        preferences[preference(accountId)] = Json.encodeToString(groups)
    }

    @Composable
    fun observe(accountId: String?): List<ForumGroup> =
        if (accountId == null) emptyList() else observeLoaded(accountId).orEmpty()

    @Composable
    fun observeLoaded(accountId: String): List<ForumGroup>? {
        val store = LocalContext.current.dataStore
        val groups = remember(store, accountId) {
            val key = preference(accountId)
            store.data.map { decode(it[key].orEmpty()) }
        }
        return groups.collectAsStateWithLifecycle(initialValue = null).value
    }

    private suspend fun update(
        context: Context,
        accountId: String,
        change: (List<ForumGroup>) -> List<ForumGroup>,
    ) {
        val key = preference(accountId)
        context.dataStore.edit { prefs ->
            val groups = change(decode(prefs[key].orEmpty()))
            if (groups.isEmpty()) prefs.remove(key) else prefs[key] = Json.encodeToString(groups)
        }
    }

    suspend fun save(
        context: Context,
        accountId: String,
        groupId: String?,
        name: String,
        forums: List<GroupForum>,
    ) = update(context, accountId) { groups ->
        val cleanName = name.trim()
        require(validName(cleanName, groupId, groups))
        val group = ForumGroup(groupId ?: UUID.randomUUID().toString(), cleanName, forums.distinctBy { it.id })
        if (groupId == null) groups + group else groups.map { if (it.id == groupId) group else it }
    }

    suspend fun delete(context: Context, accountId: String, groupId: String) =
        update(context, accountId) { groups -> groups.filterNot { it.id == groupId } }

    suspend fun removeForum(context: Context, accountId: String, forumId: Long) =
        update(context, accountId) { groups ->
            groups.map { it.copy(forums = it.forums.filterNot { forum -> forum.id == forumId }) }
        }

    fun validName(name: String, groupId: String?, groups: List<ForumGroup>): Boolean =
        name.trim().length in 1..MAX_NAME_LENGTH &&
            groups.none { it.id != groupId && it.name.equals(name.trim(), ignoreCase = true) }
}
