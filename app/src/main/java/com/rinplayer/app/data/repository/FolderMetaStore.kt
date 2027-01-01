package com.rinplayer.app.data.repository

import android.content.Context
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import org.json.JSONObject

private val Context.folderMetaDataStore by preferencesDataStore("folder_meta")

data class FolderMeta(
    val customNames: Map<Long, String> = emptyMap(),
    val coverUris: Map<Long, String> = emptyMap(),
    val defaultCoverUris: Map<Long, String> = emptyMap()
)

/**
 * 文件夹元数据（自定义标题/封面），仅应用内显示，不影响原始文件夹。
 * 存为 JSON map：folderId -> value。
 */
class FolderMetaStore(private val context: Context) {

    private object Keys {
        val CUSTOM_NAMES = stringPreferencesKey("custom_names")
        val COVER_URIS = stringPreferencesKey("cover_uris")
        val DEFAULT_COVER_URIS = stringPreferencesKey("default_cover_uris")
    }

    fun observeMeta(): Flow<FolderMeta> = context.folderMetaDataStore.data.map { prefs ->
        FolderMeta(
            customNames = prefsToMap(prefs, Keys.CUSTOM_NAMES),
            coverUris = prefsToMap(prefs, Keys.COVER_URIS),
            defaultCoverUris = prefsToMap(prefs, Keys.DEFAULT_COVER_URIS)
        )
    }

    private fun jsonToString(map: Map<Long, String>): String {
        val obj = JSONObject()
        map.forEach { (k, v) -> obj.put(k.toString(), v) }
        return obj.toString()
    }

    private fun stringToJson(text: String): JSONObject = runCatching { JSONObject(text) }.getOrElse { JSONObject() }

    private fun prefsToMap(prefs: Preferences, key: Preferences.Key<String>): Map<Long, String> {
        val text = prefs[key] ?: return emptyMap()
        val obj = stringToJson(text)
        val map = mutableMapOf<Long, String>()
        obj.keys().forEach { k ->
            runCatching {
                val id = k.toLong()
                val v = obj.getString(k)
                map[id] = v
            }
        }
        return map
    }

    suspend fun getCustomNames(): Map<Long, String> = prefsToMap(context.folderMetaDataStore.data.first(), Keys.CUSTOM_NAMES)
    suspend fun getCoverUris(): Map<Long, String> = prefsToMap(context.folderMetaDataStore.data.first(), Keys.COVER_URIS)
    suspend fun getDefaultCoverUris(): Map<Long, String> = prefsToMap(context.folderMetaDataStore.data.first(), Keys.DEFAULT_COVER_URIS)

    suspend fun setCustomName(folderId: Long, name: String) {
        val current = getCustomNames().toMutableMap()
        current[folderId] = name
        context.folderMetaDataStore.edit { it[Keys.CUSTOM_NAMES] = jsonToString(current) }
    }

    suspend fun setCoverUri(folderId: Long, uri: String) {
        val current = getCoverUris().toMutableMap()
        current[folderId] = uri
        context.folderMetaDataStore.edit { it[Keys.COVER_URIS] = jsonToString(current) }
    }

    suspend fun setDefaultCoverUri(folderId: Long, uri: String?) {
        val current = getDefaultCoverUris().toMutableMap()
        if (current[folderId] == uri) return
        if (uri == null) current.remove(folderId) else current[folderId] = uri
        context.folderMetaDataStore.edit { it[Keys.DEFAULT_COVER_URIS] = jsonToString(current) }
    }
}
