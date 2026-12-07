package com.poriai.app

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

internal data class StoredChatMessage(
    val text: String,
    val fromUser: Boolean
)

/**
 * Small local conversation store. It stores only chat text and role metadata;
 * provider credentials remain in PoriSettingsStore's encrypted storage.
 */
internal class PoriChatStore(context: Context) {
    private val prefs = context.getSharedPreferences("pori_chat_history", Context.MODE_PRIVATE)

    fun load(): List<StoredChatMessage> {
        val raw = prefs.getString(KEY_MESSAGES, null) ?: return emptyList()
        return runCatching {
            val array = JSONArray(raw)
            buildList {
                for (index in 0 until array.length()) {
                    val item = array.optJSONObject(index) ?: continue
                    val text = item.optString("text")
                    if (text.isNotBlank()) {
                        add(
                            StoredChatMessage(
                                text = text,
                                fromUser = item.optBoolean("fromUser", false)
                            )
                        )
                    }
                }
            }
        }.getOrDefault(emptyList())
    }

    fun save(messages: List<StoredChatMessage>) {
        val array = JSONArray()
        messages.takeLast(MAX_MESSAGES).forEach { message ->
            array.put(
                JSONObject()
                    .put("text", message.text)
                    .put("fromUser", message.fromUser)
            )
        }
        prefs.edit().putString(KEY_MESSAGES, array.toString()).apply()
    }

    fun clear() {
        prefs.edit().remove(KEY_MESSAGES).apply()
    }

    private companion object {
        const val KEY_MESSAGES = "messages_v1"
        const val MAX_MESSAGES = 500
    }
}
