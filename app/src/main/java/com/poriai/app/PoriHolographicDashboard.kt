package com.poriai.app

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

private data class DashboardAction(val icon: String, val title: String, val panel: String, val tint: Color)

@Composable
internal fun PoriHolographicDashboard(
    avatarState: PoriAvatarState,
    mouthOpen: Float,
    liveVoiceActive: Boolean,
    onPanel: (String) -> Unit,
    onSettings: () -> Unit
) {
    var profileOpen by remember { mutableStateOf(false) }
    val cyan = Color(0xFF72F5FF)
    val violet = Color(0xFFB79AFF)
    val screenWidthDp = LocalConfiguration.current.screenWidthDp
    val contentWidthDp = screenWidthDp.coerceAtMost(1100)
    val horizontalPadding = if (screenWidthDp >= 600) 24.dp else 12.dp
    val gridColumns = PoriAdaptiveLayoutSpec.columnsForWidth(screenWidthDp)
    val avatarHeight = PoriAdaptiveLayoutSpec.avatarHeightForWidth(screenWidthDp).dp
    val avatarSize = PoriAdaptiveLayoutSpec.avatarSizeForWidth(screenWidthDp).dp
    val transition = rememberInfiniteTransition(label = "pori-dashboard")
    val pulse by transition.animateFloat(0.94f, 1.04f, infiniteRepeatable(tween(1800, easing = FastOutSlowInEasing), RepeatMode.Reverse), label = "aura-pulse")
    val shimmer by transition.animateFloat(0.25f, 0.78f, infiniteRepeatable(tween(2400), RepeatMode.Reverse), label = "aura-shimmer")
    val actions = listOf(
        DashboardAction("✧", "AI CHAT", "CHAT", cyan),
        DashboardAction("◖", "VOICE ASSISTANT", "VOICE", violet),
        DashboardAction("♡", "EMOTION AI", "AWARENESS", Color(0xFFFF91C8)),
        DashboardAction("◉", "ACTIVE COMPANION", "COMPANION", Color(0xFF8CEBC8)),
        DashboardAction("▤", "PERSONAL MEMORY", "MEMORY", cyan),
        DashboardAction("◷", "GOALS & REMINDERS", "GOALS", Color(0xFFFFD18A)),
        DashboardAction("⌁", "SYSTEM DIAGNOSTICS", "BRAIN", violet),
        DashboardAction("⚙", "SETTINGS", "SETTING", Color(0xFF91C5FF)),
        DashboardAction("✦", "ABOUT PORI AI", "ABOUT", Color(0xFFFFA7DB))
    )
    val gridRows = (actions.size + gridColumns - 1) / gridColumns
    val availableWidth = contentWidthDp.dp - horizontalPadding * 2
    val featureCardWidth = (availableWidth - 8.dp * (gridColumns - 1)) / gridColumns
    val featureCardHeight = featureCardWidth / 1.25f
    val featureGridHeight = featureCardHeight * gridRows + 8.dp * (gridRows - 1)

    Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.TopCenter) {
    Column(
        Modifier.fillMaxWidth().widthIn(max = 1100.dp).background(Brush.verticalGradient(listOf(Color(0xFF071326), Color(0xFF0B1230), Color(0xFF100E2B)))).padding(horizontal = horizontalPadding, vertical = 8.dp).verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("PORI AI", color = Color(0xFFF0FCFF), fontSize = 25.sp, fontWeight = FontWeight.Black, letterSpacing = 2.sp)
                Text("HOLOGRAPHIC COMPANION", color = cyan, fontSize = 9.sp, letterSpacing = 2.sp)
            }
            Box(Modifier.clip(CircleShape).background(Color(0xFF103A42).copy(alpha = 0.72f)).border(1.dp, cyan.copy(alpha = shimmer), CircleShape).padding(horizontal = 10.dp, vertical = 7.dp)) {
                Text("● ONLINE", color = Color(0xFF8DFFD9), fontSize = 9.sp, fontWeight = FontWeight.Bold)
            }
            TextButton(onClick = onSettings) { Text("⚙", color = cyan, fontSize = 19.sp) }
        }

        if (profileOpen) {
            PoriProfileScreen(
                cyan = cyan,
                violet = violet,
                onBack = { profileOpen = false },
                onPanel = { panel -> profileOpen = false; onPanel(panel) },
                onSettings = { profileOpen = false; onSettings() }
            )
        } else {
            Card(
                Modifier.fillMaxWidth().height(avatarHeight),
                shape = RoundedCornerShape(24.dp),
                colors = CardDefaults.cardColors(containerColor = Color(0xFF101D3B).copy(alpha = 0.76f)),
                border = BorderStroke(1.dp, Brush.linearGradient(listOf(cyan.copy(alpha = 0.7f), violet.copy(alpha = 0.45f), Color.Transparent)))
            ) {
                Box(Modifier.fillMaxSize().background(Brush.radialGradient(listOf(Color(0xFF453B78).copy(alpha = 0.42f), Color(0xFF111B38), Color(0xFF0A1429))))) {
                    Box(Modifier.align(Alignment.Center).size(avatarSize).scale(pulse).border(1.dp, cyan.copy(alpha = shimmer * 0.45f), CircleShape).padding(10.dp).border(1.dp, violet.copy(alpha = 0.38f), CircleShape))
                    PoriFairyAvatar(state = avatarState, mouthOpen = mouthOpen, modifier = Modifier.align(Alignment.Center).size(avatarSize), size = avatarSize)
                    Column(Modifier.align(Alignment.BottomCenter).padding(bottom = 10.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                        Text("EMILIA", color = Color(0xFFF3EFFF), fontSize = 13.sp, fontWeight = FontWeight.Bold, letterSpacing = 4.sp)
                        Text(when { liveVoiceActive -> "● LISTENING • I'M HERE"; avatarState == PoriAvatarState.SPEAKING -> "✦ SPEAKING"; avatarState == PoriAvatarState.THINKING -> "◌ THINKING"; else -> "♡ YOUR AI COMPANION" }, color = cyan, fontSize = 9.sp, letterSpacing = 1.4.sp)
                    }
                    Text("⋆  ·  ✧  ·  ⋆", Modifier.align(Alignment.TopCenter).padding(top = 12.dp).alpha(shimmer), color = violet, fontSize = 18.sp)
                }
            }
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("YOUR COMPANION", color = Color(0xFFF1F5FF), fontSize = 13.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.3.sp)
                    Text("Choose a feature to begin", color = Color(0xFF9BB7D2), fontSize = 10.sp)
                }
                Text("FEATURES", color = Color(0xFF83EFD0), fontSize = 8.sp, letterSpacing = 0.8.sp)
            }
            LazyVerticalGrid(columns = GridCells.Fixed(gridColumns), modifier = Modifier.fillMaxWidth().height(featureGridHeight), verticalArrangement = Arrangement.spacedBy(8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(actions) { action ->
                    Card(onClick = { if (action.panel == "SETTING") onSettings() else onPanel(action.panel) }, modifier = Modifier.fillMaxWidth().aspectRatio(1.25f), shape = RoundedCornerShape(15.dp), colors = CardDefaults.cardColors(containerColor = Color(0xFF152440).copy(alpha = 0.88f)), border = BorderStroke(1.dp, action.tint.copy(alpha = 0.38f))) {
                        Column(Modifier.fillMaxSize().padding(7.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
                            Text(action.icon, color = action.tint, fontSize = 24.sp)
                            Text(action.title, color = Color(0xFFE5F2FF), fontSize = 8.sp, fontWeight = FontWeight.SemiBold, textAlign = TextAlign.Center, lineHeight = 10.sp)
                        }
                    }
                }
            }
        }

        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).clip(RoundedCornerShape(18.dp)).background(Color(0xFF172744)).border(1.dp, cyan.copy(alpha = 0.25f), RoundedCornerShape(18.dp)).padding(vertical = 7.dp, horizontal = 3.dp), horizontalArrangement = Arrangement.SpaceEvenly, verticalAlignment = Alignment.CenterVertically) {
            listOf(Triple("⌂", "HOME", "HOME"), Triple("▦", "DASH", "DASH"), Triple("◉", "VOICE", "VOICE"), Triple("♙", "PER", "PROFILE"), Triple("♡", "BOND", "COMPANION"), Triple("⚙", "SET", "SETTINGS")).forEach { (icon, label, target) ->
                TextButton(onClick = { when(target) { "PROFILE" -> profileOpen = true; "SETTINGS" -> onSettings(); "HOME", "DASH" -> { profileOpen = false; onPanel("CHAT") }; else -> { profileOpen = false; onPanel(target) } } }) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(icon, color = if (target == "PROFILE" && profileOpen) violet else cyan, fontSize = 17.sp)
                        Text(label, color = Color(0xFFB7C8E2), fontSize = 7.sp, letterSpacing = 0.2.sp)
                    }
                }
            }
        }
    }
    }
}

@Composable
private fun PoriProfileScreen(
    cyan: Color,
    violet: Color,
    onBack: () -> Unit,
    onPanel: (String) -> Unit,
    onSettings: () -> Unit
) {
    val context = LocalContext.current
    val prefs = remember { context.getSharedPreferences("pori_profile", android.content.Context.MODE_PRIVATE) }
    var displayName by remember { mutableStateOf(prefs.getString("display_name", "PORI AI User") ?: "PORI AI User") }
    var draftName by remember { mutableStateOf(displayName) }
    var editOpen by remember { mutableStateOf(false) }
    var aboutOpen by remember { mutableStateOf(false) }
    val bg = Color(0xFF0B1530)
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(9.dp)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            TextButton(onClick = onBack) { Text("← BACK", color = cyan) }
            Text("PER • PROFILE", color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f), textAlign = TextAlign.Center)
            TextButton(onClick = { draftName = displayName; editOpen = true }) { Text("EDIT", color = violet) }
        }
        Card(Modifier.fillMaxWidth(), shape = RoundedCornerShape(22.dp), colors = CardDefaults.cardColors(containerColor = bg), border = BorderStroke(1.dp, cyan.copy(alpha = 0.65f))) {
            Row(Modifier.fillMaxWidth().padding(14.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                Box(Modifier.size(78.dp).border(2.dp, violet, CircleShape).padding(4.dp)) {
                    PoriFairyAvatar(state = PoriAvatarState.IDLE, mouthOpen = 0f, modifier = Modifier.fillMaxSize(), size = 70.dp)
                }
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(displayName, color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                    Text("PORI AI • Local device profile", color = cyan, fontSize = 10.sp)
                    Text("Owner voice authentication: NOT ENROLLED", color = Color(0xFFFFC477), fontSize = 9.sp, fontWeight = FontWeight.SemiBold)
                }
            }
        }
        Text("ACCOUNT & PERSONALIZATION", color = cyan, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
        ProfileAction("🎙", "Voice Settings", "Live voice ও microphone controls", violet) { onPanel("VOICE") }
        ProfileAction("🛡", "Privacy & Security", "API key, memory ও privacy settings", cyan) { onSettings() }
        ProfileAction("🎨", "Appearance", "Dark / light theme ও interface", violet) { onSettings() }
        ProfileAction("🌐", "Language & Region", "বাংলা, English বা العربية voice input", cyan) { onSettings() }
        ProfileAction("🔔", "Notifications & Reminders", "লোকাল reminder controls", violet) { onPanel("REMINDER") }
        ProfileAction("🧠", "Personal Memory", "সংরক্ষিত স্মৃতি দেখুন ও পরিচালনা করুন", cyan) { onPanel("MEMORY") }
        ProfileAction("ℹ", "About PORI AI", "অ্যাপের সংস্করণ ও সীমাবদ্ধতা", violet) { aboutOpen = true }
        Card(Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = bg), border = BorderStroke(1.dp, violet.copy(alpha = 0.45f))) {
            Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text("DEVICE PROFILE", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 11.sp)
                Text("প্রোফাইলের নাম শুধু এই ফোনে সংরক্ষিত। কোনো ইমেইল, অনলাইন অ্যাকাউন্ট বা Verified পরিচয় দাবি করা হচ্ছে না।", color = Color(0xFFB6C8D2), fontSize = 10.sp)
            }
        }
        if (editOpen) {
            AlertDialog(
                onDismissRequest = { editOpen = false },
                title = { Text("প্রোফাইলের নাম") },
                text = { OutlinedTextField(value = draftName, onValueChange = { draftName = it.take(40) }, singleLine = true, label = { Text("Display name") }) },
                confirmButton = { Button(onClick = { val cleaned = draftName.trim(); if (cleaned.isNotEmpty()) { displayName = cleaned; prefs.edit().putString("display_name", cleaned).apply() }; editOpen = false }) { Text("Save") } },
                dismissButton = { TextButton(onClick = { editOpen = false }) { Text("Cancel") } }
            )
        }
        if (aboutOpen) {
            AlertDialog(
                onDismissRequest = { aboutOpen = false },
                title = { Text("About PORI AI") },
                text = { Text("PORI AI হলো Android companion app। কিছু সুবিধা API key, permissions, internet connection এবং বাস্তব ডিভাইস পরীক্ষার ওপর নির্ভরশীল। Owner voice verification এখনো সম্পূর্ণ নয়; তাই profile-এ সেটিকে NOT ENROLLED দেখানো হচ্ছে।") },
                confirmButton = { TextButton(onClick = { aboutOpen = false }) { Text("ঠিক আছে") } }
            )
        }
    }
}

@Composable
private fun ProfileAction(icon: String, title: String, subtitle: String, tint: Color, onClick: () -> Unit) {
    Card(onClick = onClick, modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(15.dp), colors = CardDefaults.cardColors(containerColor = Color(0xFF111F3D)), border = BorderStroke(1.dp, tint.copy(alpha = 0.5f))) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 13.dp, vertical = 11.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(icon, color = tint, fontSize = 22.sp)
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(title, color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                Text(subtitle, color = Color(0xFF9BB7D2), fontSize = 9.sp)
            }
            Text("›", color = tint, fontSize = 24.sp)
        }
    }
}
