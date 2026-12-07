package com.poriai.app

import android.content.Context
import org.json.JSONArray

/** User-authored notes persisted locally on this device. */
internal class PoriNotesStore(context: Context) {
    private val prefs = context.getSharedPreferences("pori_notes", Context.MODE_PRIVATE)

    @Synchronized
    fun all(): List<String> {
        val raw = prefs.getString(KEY, null) ?: return emptyList()
        return runCatching {
            val array = JSONArray(raw)
            buildList {
                for (i in 0 until array.length()) {
                    val note = array.optString(i).trim()
                    if (note.isNotBlank()) add(note)
                }
            }
        }.getOrDefault(emptyList())
    }

    @Synchronized
    fun add(value: String): Boolean {
        val clean = value.trim().take(MAX_LENGTH)
        if (clean.isBlank()) return false
        val notes = all().toMutableList()
        notes.add(clean)
        val json = JSONArray()
        notes.takeLast(MAX_NOTES).forEach(json::put)
        prefs.edit().putString(KEY, json.toString()).apply()
        return true
    }

    @Synchronized
    fun remove(value: String): Boolean {
        val notes = all()
        val updated = notes.toMutableList()
        val index = updated.indexOf(value)
        if (index < 0) return false
        updated.removeAt(index)
        val json = JSONArray()
        updated.forEach(json::put)
        prefs.edit().putString(KEY, json.toString()).apply()
        return true
    }

    fun clear() = prefs.edit().remove(KEY).apply()

    private companion object {
        const val KEY = "notes_v1"
        const val MAX_NOTES = 200
        const val MAX_LENGTH = 2000
    }
}
