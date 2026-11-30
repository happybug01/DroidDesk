package com.droiddesk.session

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.first
import org.json.JSONArray
import org.json.JSONObject

private val Context.sessionDataStore: DataStore<Preferences> by preferencesDataStore(name = "droiddesk_session")

class SessionRepository(context: Context) {

    private val dataStore = context.sessionDataStore

    suspend fun save(displayId: Int, windows: List<WindowState>) {
        dataStore.edit { prefs ->
            val root = try {
                JSONObject(prefs[SESSION_JSON] ?: "{}")
            } catch (_: Exception) {
                JSONObject()
            }
            root.put(displayId.toString(), JSONObject().apply {
                put("updatedAt", System.currentTimeMillis())
                put("windows", JSONArray().apply { windows.forEach { put(it.toJson()) } })
            })
            prefs[SESSION_JSON] = root.toString()
        }
    }

    suspend fun load(displayId: Int): List<WindowState> {
        val json = dataStore.data.first()[SESSION_JSON] ?: return emptyList()
        return try {
            val node = JSONObject(json).optJSONObject(displayId.toString()) ?: return emptyList()
            val arr = node.optJSONArray("windows") ?: return emptyList()
            (0 until arr.length()).map { WindowState.fromJson(arr.getJSONObject(it)) }
        } catch (_: Exception) {
            emptyList()
        }
    }

    suspend fun loadAll(): Map<Int, List<WindowState>> {
        val json = dataStore.data.first()[SESSION_JSON] ?: return emptyMap()
        return try {
            val root = JSONObject(json)
            root.keys().asSequence().mapNotNull { key ->
                val id = key.toIntOrNull() ?: return@mapNotNull null
                val arr = root.optJSONObject(key)?.optJSONArray("windows") ?: return@mapNotNull null
                id to (0 until arr.length()).map { WindowState.fromJson(arr.getJSONObject(it)) }
            }.toMap()
        } catch (_: Exception) {
            emptyMap()
        }
    }

    suspend fun clear() {
        dataStore.edit { it.remove(SESSION_JSON) }
    }

    companion object {
        private val SESSION_JSON = stringPreferencesKey("session_json")
    }
}
