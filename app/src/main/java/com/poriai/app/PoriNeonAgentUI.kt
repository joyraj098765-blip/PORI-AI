package com.poriai.app

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Chat
import androidx.compose.material.icons.filled.Dashboard
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

private val PoriDeepBg = Color(0xFF050816)
private val PoriCardTop = Color(0xFF18224A)
private val PoriCardBottom = Color(0xFF0A0F24)
private val PoriNeonBlue = Color(0xFF38BDF8)
private val PoriNeonPurple = Color(0xFFA855F7)
private val PoriSoftText = Color(0xFFE9D5FF)

@Composable
internal fun PoriNeonGlassBox(
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    val shape = RoundedCornerShape(18.dp)
    Column(
        modifier = modifier
            .background(Brush.verticalGradient(listOf(PoriCardTop, PoriCardBottom)), shape)
            .border(BorderStroke(1.5.dp, Brush.linearGradient(listOf(PoriNeonBlue, PoriNeonPurple))), shape)
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(12.dp),
        content = content
    )
}

@Composable
internal fun PoriNeonHomeScreen(
    statusText: String,
    isOnline: Boolean,
    avatarState: PoriAvatarState,
    mouthOpen: Float,
    onNavigate: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier.fillMaxSize()
            .background(Brush.verticalGradient(listOf(Color(0xFF0C1232), PoriDeepBg)))
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Column {
                Text("PORI AI", color = Color.White, fontSize = 23.sp, fontWeight = FontWeight.Black, letterSpacing = 1.5.sp)
                Text("YOUR PERSONAL AI ASSISTANT", color = PoriSoftText.copy(alpha = 0.75f), fontSize = 9.sp, letterSpacing = 1.sp)
            }
            Text(if (isOnline) "● ONLINE" else "● OFFLINE", color = if (isOnline) Color(0xFF34D399) else Color(0xFFFFB86B), fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
        }
        Row(Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Column(Modifier.weight(0.46f).fillMaxHeight(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                val items = listOf(
                    Triple("Chat", "Talk with Emilia", "CHAT"),
                    Triple("Voice", "Speak to Emilia", "VOICE"),
                    Triple("Memory", "Remember & Recall", "MEMORY"),
                    Triple("Skills", "Agent Tools", "SKILLS"),
                    Triple("Settings", "Customize PORI", "SETTINGS")
                )
                items.forEach { (title, subtitle, destination) ->
                    PoriNeonGlassBox(Modifier.weight(1f).fillMaxWidth(), onClick = {
                        if (destination == "SETTINGS") onNavigate("SETTINGS") else onNavigate(destination)
                    }) {
                        Text(title, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                        Text(subtitle, color = PoriSoftText.copy(alpha = 0.72f), fontSize = 9.sp)
                    }
                }
            }
            PoriNeonGlassBox(Modifier.weight(0.54f).fillMaxHeight()) {
                Box(Modifier.fillMaxSize()) {
                    PoriHologramVisual(
                        state = avatarState,
                        mouthOpen = mouthOpen,
                        modifier = Modifier.fillMaxSize()
                    )
                    Text(
                        statusText,
                        color = Color.White,
                        fontSize = 10.sp,
                        modifier = Modifier.align(Alignment.BottomStart)
                            .background(Color(0xBB060918), RoundedCornerShape(8.dp))
                            .padding(7.dp)
                    )
                }
            }
        }
    }
}

@Composable
internal fun PoriNeonVoiceScreen(
    listening: Boolean,
    status: String,
    avatarState: PoriAvatarState,
    mouthOpen: Float,
    onMic: () -> Unit
) {
    Column(
        Modifier.fillMaxWidth().height(520.dp).background(Brush.verticalGradient(listOf(Color(0xFF0C1232), PoriDeepBg))).padding(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        PoriNeonGlassBox(Modifier.fillMaxWidth()) {
            Text(if (listening) "EMILIA IS LISTENING..." else "EMILIA • VOICE MODE", color = Color.White, fontWeight = FontWeight.Bold)
            Text(status, color = PoriSoftText.copy(alpha = 0.8f), fontSize = 11.sp)
        }
        PoriNeonGlassBox(Modifier.fillMaxWidth().height(300.dp).padding(vertical = 12.dp)) {
            PoriHologramVisual(state = avatarState, mouthOpen = mouthOpen, modifier = Modifier.fillMaxSize())
        }
        Surface(
            modifier = Modifier.size(72.dp).clickable(onClick = onMic),
            shape = CircleShape,
            color = PoriNeonPurple,
            border = BorderStroke(2.dp, PoriNeonBlue)
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(if (listening) Icons.Filled.Stop else Icons.Filled.Mic, contentDescription = "Toggle microphone", tint = Color.White, modifier = Modifier.size(32.dp))
            }
        }
    }
}

@Composable
internal fun PoriNeonDashboardScreen(
    avatarState: PoriAvatarState,
    mouthOpen: Float,
    onQuickCommand: (String) -> Unit
) {
    Column(
        Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Color(0xFF0C1232), PoriDeepBg))).padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Text("PORI AI • STATUS & QUICK ACTIONS", color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.Bold)
        PoriNeonGlassBox(Modifier.fillMaxWidth()) {
            Text("System Status: READY", color = Color(0xFF34D399), fontWeight = FontWeight.SemiBold)
            Text("Emilia • AI Agent • Local Memory • Android Tools", color = PoriSoftText, fontSize = 11.sp)
        }
        listOf(
            "Open WhatsApp" to "হোয়াটসঅ্যাপ খোলো",
            "Save Quick Note" to "নোট রাখো আজকে কাজের পরিকল্পনা চেক করতে হবে",
            "Recall Memory" to "আমার সেভ করা তথ্য দেখাও",
            "Open Agent Skills" to "আমার কী কী Tool আছে দেখাও"
        ).forEach { (label, command) ->
            PoriNeonGlassBox(Modifier.fillMaxWidth(), onClick = { onQuickCommand(command) }) {
                Text(label, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                Text(command, color = PoriSoftText.copy(alpha = 0.75f), fontSize = 10.sp)
            }
        }
        PoriNeonGlassBox(Modifier.fillMaxWidth().height(140.dp)) {
            PoriHologramVisual(state = avatarState, mouthOpen = mouthOpen, modifier = Modifier.fillMaxSize())
        }
    }
}

@Composable
internal fun PoriNeonBottomNavigation(
    activePanel: String,
    settingsOpen: Boolean,
    listening: Boolean,
    onPanel: (String) -> Unit,
    onSettings: () -> Unit,
    onMic: () -> Unit
) {
    Row(
        Modifier.fillMaxWidth().background(PoriCardBottom)
            .padding(horizontal = 12.dp, vertical = 7.dp),
        horizontalArrangement = Arrangement.SpaceAround,
        verticalAlignment = Alignment.CenterVertically
    ) {
        PoriNeonNavItem("Home", Icons.Filled.Home, activePanel == "HOME" && !settingsOpen) { onPanel("HOME") }
        PoriNeonNavItem("Chat", Icons.Filled.Chat, activePanel == "CHAT" && !settingsOpen) { onPanel("CHAT") }
        Surface(
            modifier = Modifier.size(52.dp).clickable(onClick = onMic),
            shape = CircleShape,
            color = PoriNeonPurple,
            border = BorderStroke(2.dp, PoriNeonBlue)
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(if (listening) Icons.Filled.Stop else Icons.Filled.Mic, contentDescription = "Voice", tint = Color.White)
            }
        }
        PoriNeonNavItem("Dashboard", Icons.Filled.Dashboard, activePanel == "DASHBOARD" && !settingsOpen) { onPanel("DASHBOARD") }
        PoriNeonNavItem("Settings", Icons.Filled.Settings, settingsOpen) { onSettings() }
    }
}

@Composable
private fun PoriNeonNavItem(
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    selected: Boolean,
    onClick: () -> Unit
) {
    Column(Modifier.clickable(onClick = onClick).padding(horizontal = 7.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Icon(icon, contentDescription = label, tint = if (selected) PoriNeonBlue else PoriSoftText.copy(alpha = 0.6f))
        Text(label, color = if (selected) PoriNeonBlue else PoriSoftText.copy(alpha = 0.6f), fontSize = 9.sp)
    }
}
