package com.poriai.app

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
internal fun PoriAndroidSkillsPanel() {
    val context = LocalContext.current
    var selected by remember { mutableStateOf(PoriSkillId.OPEN_WEB) }
    var input by remember { mutableStateOf("") }
    var pending by remember { mutableStateOf(false) }
    var status by remember { mutableStateOf("প্রতিটি action চালানোর আগে preview দেখে নিশ্চিত করো।") }
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("ANDROID SKILL RUNTIME", color = androidx.compose.ui.graphics.Color(0xFF78F3EC), fontSize = 13.sp)
        PoriSkillRuntime.skills.forEach { skill ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Column(Modifier.weight(1f)) {
                    Text(skill.title, fontSize = 12.sp)
                    Text(skill.description, fontSize = 10.sp, color = androidx.compose.ui.graphics.Color.Gray)
                }
                RadioButton(selected == skill.id, onClick = { selected = skill.id; pending = false })
            }
        }
        OutlinedTextField(value = input, onValueChange = { input = it; pending = false }, modifier = Modifier.fillMaxWidth(), label = { Text("ওয়েব ঠিকানা / নম্বর / ইমেইল / জায়গা") })
        Button(onClick = {
            if (input.isNotBlank()) {
                pending = true
                status = "নিশ্চিত করো: ${PoriSkillRuntime.skills.first { it.id == selected }.title} — $input"
            } else status = "প্রথমে প্রয়োজনীয় তথ্য লিখো।"
        }, enabled = input.isNotBlank()) { Text("Action Preview") }
        if (pending) {
            Text(status, fontSize = 11.sp)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(onClick = {
                    val result = PoriSkillRuntime.execute(context, selected, input)
                    status = result.fold({ "Android app খোলা হয়েছে। পরবর্তী ধাপ সংশ্লিষ্ট অ্যাপে সম্পন্ন করো।" }, { "চালানো যায়নি: ${it.message}" })
                    pending = false
                }) { Text("আমি নিশ্চিত — চালাও") }
                OutlinedButton(onClick = { pending = false; status = "Action বাতিল করা হয়েছে।" }) { Text("বাতিল") }
            }
        } else Text(status, fontSize = 11.sp)
    }
}
