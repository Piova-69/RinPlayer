package com.rinplayer.app.data.repository

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.first
import org.json.JSONObject

private val Context.subtitleSelectionDataStore by preferencesDataStore("subtitle_selections")

/**
 * 手动指定的字幕绑定（仅应用内记忆，不改动原始文件）。
 */
data class SubtitleSelection(
    val audioUri: String,
    val folderId: Long,
    val relativePath: String,
    val audioFileName: String,
    val subtitleUri: String,
    val subtitleFileName: String?,
    val updatedAt: Long
)

/**
 * 手动字幕绑定的持久化存储：audioUri -> 字幕 content uri。
 *
 * 与 [FolderMetaStore] 一样使用独立 DataStore + JSON map，不涉及 Room 表结构变更。
 * 查找时优先按 audioUri 命中，URI 变化时用 folderId + relativePath 兜底。
 */
class SubtitleSelectionStore(
    private val dataStore: DataStore<Preferences>
) {

    constructor(context: Context) : this(context.subtitleSelectionDataStore)

    private object Keys {
        val ENTRIES = stringPreferencesKey("entries")
    }

    suspend fun find(audioUri: String, folderId: Long, relativePath: String): SubtitleSelection? {
        val entries = readEntries()
        entries[audioUri]?.let { return it }
        if (relativePath.isBlank()) return null
        return entries.values
            .filter { it.folderId == folderId && it.relativePath == relativePath }
            .maxByOrNull { it.updatedAt }
    }

    suspend fun save(selection: SubtitleSelection) {
        dataStore.edit { prefs ->
            val entries = decode(prefs[Keys.ENTRIES]).filterValues {
                !it.matchesPath(selection.folderId, selection.relativePath)
            }.toMutableMap()
            entries[selection.audioUri] = selection
            prefs[Keys.ENTRIES] = encode(trim(entries))
        }
    }

    private fun SubtitleSelection.matchesPath(folder: Long?, path: String?) =
        !path.isNullOrBlank() && folderId == folder && relativePath == path

    suspend fun remove(audioUri: String, folderId: Long? = null, relativePath: String? = null) {
        dataStore.edit { prefs ->
            val entries = decode(prefs[Keys.ENTRIES])
            val direct = entries[audioUri]
            val updated = entries.filterValues {
                it.audioUri != audioUri &&
                    !it.matchesPath(folderId, relativePath) &&
                    !it.matchesPath(direct?.folderId, direct?.relativePath)
            }
            if (updated.size == entries.size) return@edit
            if (updated.isEmpty()) {
                prefs.remove(Keys.ENTRIES)
            } else {
                prefs[Keys.ENTRIES] = encode(updated.values)
            }
        }
    }

    suspend fun removeByFolder(folderId: Long) {
        dataStore.edit { prefs ->
            val entries = decode(prefs[Keys.ENTRIES])
            val updated = entries.filterValues { it.folderId != folderId }
            if (updated.size == entries.size) return@edit
            if (updated.isEmpty()) {
                prefs.remove(Keys.ENTRIES)
            } else {
                prefs[Keys.ENTRIES] = encode(updated.values)
            }
        }
    }

    private suspend fun readEntries(): Map<String, SubtitleSelection> {
        val prefs = dataStore.data.first()
        return decode(prefs[Keys.ENTRIES])
    }

    /** 防止长期使用后 JSON 无限增长：只保留最近更新的若干条。 */
    private fun trim(entries: Map<String, SubtitleSelection>): Collection<SubtitleSelection> {
        if (entries.size <= MAX_ENTRIES) return entries.values
        return entries.values.sortedByDescending { it.updatedAt }.take(MAX_ENTRIES)
    }

    internal fun encode(entries: Collection<SubtitleSelection>): String {
        val root = JSONObject()
        entries.forEach { selection ->
            val item = JSONObject()
            item.put("folderId", selection.folderId)
            item.put("relativePath", selection.relativePath)
            item.put("audioFileName", selection.audioFileName)
            item.put("subtitleUri", selection.subtitleUri)
            selection.subtitleFileName?.let { item.put("subtitleFileName", it) }
            item.put("updatedAt", selection.updatedAt)
            root.put(selection.audioUri, item)
        }
        return root.toString()
    }

    internal fun decode(raw: String?): Map<String, SubtitleSelection> {
        if (raw.isNullOrBlank()) return emptyMap()
        val root = runCatching { JSONObject(raw) }.getOrNull() ?: return emptyMap()
        val result = mutableMapOf<String, SubtitleSelection>()
        val keys = root.keys()
        while (keys.hasNext()) {
            val key = keys.next()
            val item = root.optJSONObject(key) ?: continue
            val subtitleUri = item.optString("subtitleUri")
            if (subtitleUri.isBlank()) continue
            result[key] = SubtitleSelection(
                audioUri = key,
                folderId = item.optLong("folderId"),
                relativePath = item.optString("relativePath"),
                audioFileName = item.optString("audioFileName"),
                subtitleUri = subtitleUri,
                subtitleFileName = item.optString("subtitleFileName").takeIf { it.isNotBlank() },
                updatedAt = item.optLong("updatedAt")
            )
        }
        return result
    }

    private companion object {
        const val MAX_ENTRIES = 2000
    }
}
