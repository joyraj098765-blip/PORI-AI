package com.poriai.app

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

/** Explicit, user-controlled memories stored locally on this device. */
internal class PoriMemoryStore(context: Context) {
    private val prefs = context.getSharedPreferences("pori_memory", Context.MODE_PRIVATE)

    @Synchronized
    fun all(): List<String> {
        val raw = prefs.getString(KEY, null) ?: return emptyList()
        return runCatching {
            val array = JSONArray(raw)
            buildList {
                for (i in 0 until array.length()) {
                    val value = array.optString(i).trim()
                    if (value.isNotBlank()) add(value)
                }
            }
        }.getOrDefault(emptyList())
    }

    @Synchronized
    fun remember(value: String): Boolean {
        val clean = value.trim().take(MAX_LENGTH)
        if (clean.isBlank()) return false
        val values = all().toMutableList()
        if (values.any { it.equals(clean, ignoreCase = true) }) return false
        values.add(clean)
        val array = JSONArray()
        values.takeLast(MAX_ITEMS).forEach(array::put)
        prefs.edit().putString(KEY, array.toString()).apply()
        return true
    }

    @Synchronized
    fun forget(value: String): Boolean {
        val values = all().filterNot { it.equals(value.trim(), ignoreCase = true) }
        if (values.size == all().size) return false
        val array = JSONArray()
        values.forEach(array::put)
        prefs.edit().putString(KEY, array.toString()).apply()
        return true
    }

    fun clear() = prefs.edit().remove(KEY).apply()

    fun asPromptContext(): String {
        val values = all()
        if (values.isEmpty()) return ""
        return "ব্যবহারকারী স্পষ্টভাবে যেসব তথ্য মনে রাখতে বলেছেন:\n" +
            values.joinToString("\n") { "- $it" } +
            "\nএগুলো প্রাসঙ্গিক হলেই ব্যবহার করবে; অনুমান করে নতুন ব্যক্তিগত তথ্য যোগ করবে না।"
    }

    private companion object {
        const val KEY = "explicit_memories_v1"
        const val MAX_ITEMS = 100
        const val MAX_LENGTH = 500
    }
}
