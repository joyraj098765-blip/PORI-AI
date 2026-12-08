package com.poriai.app

import android.content.Context
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

internal data class PoriGoal(
    val id: String,
    val title: String,
    val createdAt: Long,
    val completedAt: Long? = null
)

internal class PoriGoalStore(context: Context) {
    private val prefs = context.getSharedPreferences("pori_long_term_goals", Context.MODE_PRIVATE)

    @Synchronized
    fun all(): List<PoriGoal> {
        val raw = prefs.getString(KEY, null) ?: return emptyList()
        return runCatching {
            val array = JSONArray(raw)
            buildList {
                for (i in 0 until array.length()) {
                    val item = array.optJSONObject(i) ?: continue
                    val id = item.optString("id")
                    val title = item.optString("title").trim()
                    if (id.isNotBlank() && title.isNotBlank()) {
                        add(PoriGoal(id, title, item.optLong("createdAt"), item.optLong("completedAt").takeIf { it > 0 }))
                    }
                }
            }
        }.getOrDefault(emptyList())
    }

    @Synchronized
    fun add(title: String): Boolean {
        val clean = title.trim().take(180)
        if (clean.isBlank() || all().any { it.title.equals(clean, ignoreCase = true) && it.completedAt == null }) return false
        persist(all() + PoriGoal(UUID.randomUUID().toString(), clean, System.currentTimeMillis()))
        return true
    }

    @Synchronized
    fun setCompleted(id: String, completed: Boolean) {
        persist(all().map {
            if (it.id == id) it.copy(completedAt = if (completed) System.currentTimeMillis() else null) else it
        })
    }

    @Synchronized
    fun delete(id: String) {
        persist(all().filterNot { it.id == id })
    }

    private fun persist(goals: List<PoriGoal>) {
        val array = JSONArray()
        goals.takeLast(MAX_GOALS).forEach { goal ->
            array.put(JSONObject().put("id", goal.id).put("title", goal.title)
                .put("createdAt", goal.createdAt).put("completedAt", goal.completedAt ?: 0L))
        }
        prefs.edit().putString(KEY, array.toString()).apply()
    }

    private companion object {
        const val KEY = "goals_v1"
        const val MAX_GOALS = 100
    }
}

@Composable
internal fun PoriGoalPanel() {
    val context = LocalContext.current
    val store = remember { PoriGoalStore(context) }
    val goals = remember { mutableStateListOf<PoriGoal>().apply { addAll(store.all()) } }
    var draft by remember { mutableStateOf("") }
    var status by remember { mutableStateOf("") }

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("LONG-TERM GOALS • ফোনেই সংরক্ষিত")
        OutlinedTextField(
            value = draft, onValueChange = { draft = it.take(180) },
            modifier = Modifier.fillMaxWidth(), label = { Text("তোমার লক্ষ্য লিখো") }, singleLine = true
        )
        Button(enabled = draft.isNotBlank(), onClick = {
            if (store.add(draft)) {
                goals.clear(); goals.addAll(store.all())
                draft = ""
                status = "লক্ষ্যটি সংরক্ষিত হয়েছে।"
            } else status = "লক্ষ্যটি ফাঁকা অথবা আগে থেকেই সক্রিয় আছে।"
        }) { Text("লক্ষ্য যোগ করো") }
        if (status.isNotBlank()) Text(status)
        goals.sortedBy { it.completedAt ?: Long.MAX_VALUE }.forEach { goal ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Row(Modifier.weight(1f)) {
                    Checkbox(
                        checked = goal.completedAt != null,
                        onCheckedChange = { checked ->
                            store.setCompleted(goal.id, checked)
                            goals.clear(); goals.addAll(store.all())
                        }
                    )
                    Column(Modifier.weight(1f)) {
                        Text(goal.title)
                        Text(if (goal.completedAt == null) "চলমান লক্ষ্য" else "সম্পন্ন")
                    }
                }
                OutlinedButton(onClick = {
                    store.delete(goal.id)
                    goals.removeAll { it.id == goal.id }
                }) { Text("মুছুন") }
            }
        }
        if (goals.isEmpty()) Text("এখনো কোনো লক্ষ্য যোগ করা হয়নি।")
    }
}
