package com.paperly.app.data.sync

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.first
import org.json.JSONException
import org.json.JSONObject

/**
 * What this device last saw of each book in the cloud: document id -> SHA-256 of the file at that moment. It tells
 * "the other device changed it" from "I changed it" and "someone deleted it" from "not uploaded yet". It belongs
 * to one Google account; another account starts empty. A broken value reads as empty (nothing is then deleted).
 */
@Singleton
class LibraryBase @Inject constructor(private val settings: DataStore<Preferences>) {

    /** The map of [uid]'s books; a different account than the stored one resets it first. */
    suspend fun all(uid: String): Map<String, String> {
        val (owner, map) = read()
        if (owner == uid) return map
        write(uid, emptyMap())
        return emptyMap()
    }

    suspend fun set(id: String, sha256: String) = change { it + (id to sha256) }

    suspend fun remove(id: String) = change { it - id }

    private suspend fun change(update: (Map<String, String>) -> Map<String, String>) {
        settings.edit { prefs ->
            val (owner, map) = parse(prefs[SyncPrefs.LIBRARY_BASE])
            if (owner != null) prefs[SyncPrefs.LIBRARY_BASE] = encode(owner, update(map))
        }
    }

    private suspend fun read(): Pair<String?, Map<String, String>> =
        parse(settings.data.first()[SyncPrefs.LIBRARY_BASE])

    private suspend fun write(uid: String, map: Map<String, String>) {
        settings.edit { it[SyncPrefs.LIBRARY_BASE] = encode(uid, map) }
    }

    private fun encode(uid: String, map: Map<String, String>): String =
        JSONObject().put("uid", uid).put("map", JSONObject(map)).toString()

    private fun parse(raw: String?): Pair<String?, Map<String, String>> = try {
        val root = JSONObject(raw ?: "")
        val books = root.optJSONObject("map")
        val map = books?.keys()?.asSequence()?.associateWith { books.optString(it) }.orEmpty()
        root.optString("uid").ifEmpty { null } to map
    } catch (e: JSONException) {
        null to emptyMap()
    }
}
