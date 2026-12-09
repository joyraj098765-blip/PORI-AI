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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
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
    val cyan = Color(0xFF72F5FF)
    val violet = Color(0xFFB79AFF)
    val transition = rememberInfiniteTransition(label = "pori-dashboard")
    val pulse by transition.animateFloat(
        initialValue = 0.94f, targetValue = 1.04f,
        animationSpec = infiniteRepeatable(tween(1800, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "aura-pulse"
    )
    val shimmer by transition.animateFloat(
        initialValue = 0.25f, targetValue = 0.78f,
        animationSpec = infiniteRepeatable(tween(2400), RepeatMode.Reverse),
        label = "aura-shimmer"
    )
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

    Column(
        Modifier.fillMaxWidth()
            .background(Brush.verticalGradient(listOf(Color(0xFF071326), Color(0xFF0B1230), Color(0xFF100E2B))))
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("PORI AI", color = Color(0xFFF0FCFF), fontSize = 25.sp, fontWeight = FontWeight.Black, letterSpacing = 2.sp)
                Text("HOLOGRAPHIC COMPANION", color = cyan, fontSize = 9.sp, letterSpacing = 2.sp)
            }
            Box(
                Modifier.clip(CircleShape)
                    .background(Color(0xFF103A42).copy(alpha = 0.72f))
                    .border(1.dp, cyan.copy(alpha = shimmer), CircleShape)
                    .padding(horizontal = 10.dp, vertical = 7.dp)
            ) {
                Text("● ONLINE", color = Color(0xFF8DFFD9), fontSize = 9.sp, fontWeight = FontWeight.Bold)
            }
            TextButton(onClick = onSettings, modifier = Modifier.padding(start = 4.dp)) { Text("⚙", color = cyan, fontSize = 19.sp) }
        }

        Card(
            Modifier.fillMaxWidth().height(210.dp),
            shape = RoundedCornerShape(24.dp),
            colors = CardDefaults.cardColors(containerColor = Color(0xFF101D3B).copy(alpha = 0.76f)),
            border = BorderStroke(1.dp, Brush.linearGradient(listOf(cyan.copy(alpha = 0.7f), violet.copy(alpha = 0.45f), Color.Transparent)))
        ) {
            Box(Modifier.fillMaxSize().background(Brush.radialGradient(listOf(Color(0xFF453B78).copy(alpha = 0.42f), Color(0xFF111B38), Color(0xFF0A1429))))) {
                Box(
                    Modifier.align(Alignment.Center).size(180.dp).scale(pulse)
                        .border(1.dp, cyan.copy(alpha = shimmer * 0.45f), CircleShape)
                        .padding(10.dp).border(1.dp, violet.copy(alpha = 0.38f), CircleShape)
                )
                PoriFairyAvatar(
                    state = avatarState,
                    mouthOpen = mouthOpen,
                    modifier = Modifier.align(Alignment.Center).size(180.dp),
                    size = 180.dp
                )
                Column(Modifier.align(Alignment.BottomCenter).padding(bottom = 10.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("EMILIA", color = Color(0xFFF3EFFF), fontSize = 13.sp, fontWeight = FontWeight.Bold, letterSpacing = 4.sp)
                    Text(
                        when {
                            liveVoiceActive -> "● LISTENING • I'M HERE"
                            avatarState == PoriAvatarState.SPEAKING -> "✦ SPEAKING"
                            avatarState == PoriAvatarState.THINKING -> "◌ THINKING"
                            else -> "♡ YOUR AI COMPANION"
                        },
                        color = cyan, fontSize = 9.sp, letterSpacing = 1.4.sp
                    )
                }
                Text("⋆  ·  ✧  ·  ⋆", Modifier.align(Alignment.TopCenter).padding(top = 12.dp).alpha(shimmer), color = violet, fontSize = 18.sp)
            }
        }

        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("YOUR COMPANION", color = Color(0xFFF1F5FF), fontSize = 13.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.3.sp)
                Text("Choose a feature to begin", color = Color(0xFF9BB7D2), fontSize = 10.sp)
            }
            Text("ALL SYSTEMS READY", color = Color(0xFF83EFD0), fontSize = 8.sp, letterSpacing = 0.8.sp)
        }

        LazyVerticalGrid(
            columns = GridCells.Fixed(3),
            modifier = Modifier.fillMaxWidth().height(186.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(actions) { action ->
                Card(
                    onClick = { if (action.panel == "SETTING") onSettings() else onPanel(action.panel) },
                    modifier = Modifier.fillMaxWidth().aspectRatio(1.02f),
                    shape = RoundedCornerShape(15.dp),
                    colors = CardDefaults.cardColors(containerColor = Color(0xFF152440).copy(alpha = 0.88f)),
                    border = BorderStroke(1.dp, action.tint.copy(alpha = 0.38f))
                ) {
                    Column(
                        Modifier.fillMaxSize().padding(7.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        Text(action.icon, color = action.tint, fontSize = 24.sp, fontWeight = FontWeight.Light)
                        Text(action.title, color = Color(0xFFE5F2FF), fontSize = 8.sp, fontWeight = FontWeight.SemiBold, textAlign = TextAlign.Center, lineHeight = 10.sp)
                    }
                }
            }
        }
        Row(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp))
                .background(Color(0xFF172744)).border(1.dp, cyan.copy(alpha = 0.25f), RoundedCornerShape(18.dp))
                .padding(vertical = 9.dp, horizontal = 8.dp),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically
        ) {
            listOf(Triple("⌂", "HOME", "CHAT"), Triple("▦", "DASHBOARD", "CHAT"), Triple("◉", "VOICE", "VOICE"), Triple("♡", "COMPANION", "COMPANION"), Triple("⋯", "MORE", "SETTING")).forEach { (icon, label, panel) ->
                TextButton(onClick = { if (panel == "SETTING") onSettings() else onPanel(panel) }) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(icon, color = cyan, fontSize = 17.sp)
                        Text(label, color = Color(0xFFB7C8E2), fontSize = 7.sp, letterSpacing = 0.3.sp)
                    }
                }
            }
        }
    }
}
