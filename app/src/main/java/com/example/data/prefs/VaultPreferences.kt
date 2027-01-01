package com.example.data.prefs

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import org.json.JSONObject

private val Context.vaultDataStore: DataStore<Preferences> by preferencesDataStore(name = "instavault_prefs")

data class VaultSettings(
    val treeUri: String = "",
    val sourceType: String = "folder", // "folder" or "zip"
    val zipUris: List<String> = emptyList(),
    val language: String = "ar", // "ar" or "en"
    val themeMode: String = "system", // "system", "light", "dark"
    val myNames: Set<String> = emptySet(),
    val lastIndexedAt: Long = 0L,
    val totalDiscoveredFiles: Int = 0,
    val totalHtmlFiles: Int = 0,
    val isIndexComplete: Boolean = false
)

class VaultPreferences(private val context: Context) {
    private object Keys {
        val TREE_URI = stringPreferencesKey("tree_uri")
        val SOURCE_TYPE = stringPreferencesKey("source_type")
        val ZIP_URIS_CSV = stringPreferencesKey("zip_uris_csv")
        val LANGUAGE = stringPreferencesKey("language")
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val MY_NAMES = stringSetPreferencesKey("my_names")
        val LAST_INDEXED_AT = longPreferencesKey("last_indexed_at")
        val TOTAL_DISCOVERED_FILES = intPreferencesKey("total_discovered_files")
        val TOTAL_HTML_FILES = intPreferencesKey("total_html_files")
        val IS_INDEX_COMPLETE = intPreferencesKey("is_index_complete")
        val FOLLOWER_QUEUE_JSON = stringPreferencesKey("follower_queue_progress_json")
    }

    val settingsFlow: Flow<VaultSettings> = context.vaultDataStore.data.map { prefs ->
        val rawZips = prefs[Keys.ZIP_URIS_CSV].orEmpty()
        VaultSettings(
            treeUri = prefs[Keys.TREE_URI].orEmpty(),
            sourceType = prefs[Keys.SOURCE_TYPE] ?: "folder",
            zipUris = if (rawZips.isBlank()) emptyList() else rawZips.split("\n").filter { it.isNotBlank() },
            language = prefs[Keys.LANGUAGE] ?: "ar",
            themeMode = prefs[Keys.THEME_MODE] ?: "system",
            myNames = prefs[Keys.MY_NAMES] ?: emptySet(),
            lastIndexedAt = prefs[Keys.LAST_INDEXED_AT] ?: 0L,
            totalDiscoveredFiles = prefs[Keys.TOTAL_DISCOVERED_FILES] ?: 0,
            totalHtmlFiles = prefs[Keys.TOTAL_HTML_FILES] ?: 0,
            isIndexComplete = (prefs[Keys.IS_INDEX_COMPLETE] ?: 0) == 1
        )
    }

    suspend fun getSettings(): VaultSettings = settingsFlow.first()

    suspend fun setTreeUri(uri: String) {
        context.vaultDataStore.edit {
            it[Keys.TREE_URI] = uri
            it[Keys.SOURCE_TYPE] = "folder"
        }
    }

    suspend fun setZipUris(uris: List<String>) {
        context.vaultDataStore.edit {
            it[Keys.ZIP_URIS_CSV] = uris.joinToString("\n")
            it[Keys.SOURCE_TYPE] = "zip"
        }
    }

    suspend fun setLanguage(lang: String) {
        context.vaultDataStore.edit { it[Keys.LANGUAGE] = lang }
    }

    suspend fun setThemeMode(mode: String) {
        context.vaultDataStore.edit { it[Keys.THEME_MODE] = mode }
    }

    suspend fun setMyNames(names: Set<String>) {
        context.vaultDataStore.edit {
            it[Keys.MY_NAMES] = names.map { n -> n.trim() }.filter { n -> n.isNotEmpty() }.toSet()
        }
    }

    suspend fun updateIndexStats(
        discoveredFiles: Int,
        htmlFiles: Int,
        lastIndexedAt: Long,
        complete: Boolean
    ) {
        context.vaultDataStore.edit {
            it[Keys.TOTAL_DISCOVERED_FILES] = discoveredFiles
            it[Keys.TOTAL_HTML_FILES] = htmlFiles
            it[Keys.LAST_INDEXED_AT] = lastIndexedAt
            it[Keys.IS_INDEX_COMPLETE] = if (complete) 1 else 0
        }
    }

    val queueProgressFlow: Flow<Map<String, Int>> = context.vaultDataStore.data.map { prefs ->
        val raw = prefs[Keys.FOLLOWER_QUEUE_JSON].orEmpty()
        if (raw.isBlank()) {
            emptyMap()
        } else {
            runCatching {
                val obj = JSONObject(raw)
                buildMap {
                    val keys = obj.keys()
                    while (keys.hasNext()) {
                        val k = keys.next()
                        put(k, obj.optInt(k, 0).coerceAtLeast(0))
                    }
                }
            }.getOrDefault(emptyMap())
        }
    }

    suspend fun setQueueIndex(category: String, index: Int) {
        context.vaultDataStore.edit { prefs ->
            val raw = prefs[Keys.FOLLOWER_QUEUE_JSON].orEmpty()
            val obj = if (raw.isBlank()) JSONObject() else runCatching { JSONObject(raw) }.getOrDefault(JSONObject())
            obj.put(category, index.coerceAtLeast(0))
            prefs[Keys.FOLLOWER_QUEUE_JSON] = obj.toString()
        }
    }

    suspend fun clearQueueIndex(category: String) {
        context.vaultDataStore.edit { prefs ->
            val raw = prefs[Keys.FOLLOWER_QUEUE_JSON].orEmpty()
            if (raw.isBlank()) return@edit
            val obj = runCatching { JSONObject(raw) }.getOrDefault(JSONObject())
            obj.remove(category)
            prefs[Keys.FOLLOWER_QUEUE_JSON] = obj.toString()
        }
    }

    suspend fun clearIndexStats() {
        context.vaultDataStore.edit {
            it[Keys.LAST_INDEXED_AT] = 0L
            it[Keys.TOTAL_DISCOVERED_FILES] = 0
            it[Keys.TOTAL_HTML_FILES] = 0
            it[Keys.IS_INDEX_COMPLETE] = 0
            it.remove(Keys.FOLLOWER_QUEUE_JSON)
        }
    }
}
