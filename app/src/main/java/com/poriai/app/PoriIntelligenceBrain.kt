package com.poriai.app

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Divider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

private enum class BrainReadiness { READY, PARTIAL, PLANNED }
private data class BrainModule(val id: Int, val name: String, val purpose: String, val readiness: BrainReadiness)

private object PoriBrainRegistry {
    val modules = listOf(
        BrainModule(1, "Natural Language Understanding", "Configured AI model interprets user text", BrainReadiness.READY),
        BrainModule(2, "Reasoning Intelligence", "Reasoning through the configured AI model", BrainReadiness.READY),
        BrainModule(3, "Context Awareness", "Conversation history is supplied to the model", BrainReadiness.READY),
        BrainModule(4, "Smart Memory", "Explicitly saved local memories enter prompt context", BrainReadiness.PARTIAL),
        BrainModule(5, "Planning Intelligence", "Local agent planner creates a step outline", BrainReadiness.PARTIAL),
        BrainModule(6, "Tool Intelligence", "Android actions with user confirmation", BrainReadiness.PARTIAL),
        BrainModule(7, "Task Orchestration", "Basic planning; multi-step execution pending", BrainReadiness.PARTIAL),
        BrainModule(8, "Knowledge Intelligence", "Knowledge from configured AI model", BrainReadiness.PARTIAL),
        BrainModule(9, "Self Evaluation", "Reviewer pass in multi-agent mode", BrainReadiness.PARTIAL),
        BrainModule(10, "Uncertainty Intelligence", "Qualitative evidence, assumptions and unknowns in response guidance", BrainReadiness.PARTIAL),
        BrainModule(11, "Multimodal Intelligence", "Image analysis; broader modality routing pending", BrainReadiness.PARTIAL),
        BrainModule(12, "Adaptive Intelligence", "Preference learning from feedback", BrainReadiness.PLANNED),
        BrainModule(13, "Privacy Intelligence", "Local-first memory and optional cloud account foundation", BrainReadiness.PARTIAL),
        BrainModule(14, "Security Intelligence", "Android permission and confirmation gates", BrainReadiness.PARTIAL),
        BrainModule(15, "Recovery Intelligence", "Basic network and request error handling", BrainReadiness.PARTIAL),
        BrainModule(16, "Meta-Cognition", "Structured reflection over reasoning steps", BrainReadiness.PLANNED),
        BrainModule(17, "Predictive Intelligence", "Prediction of likely next user needs", BrainReadiness.PLANNED),
        BrainModule(18, "Causal Reasoning", "Separates observed correlation, causal hypotheses and alternative explanations", BrainReadiness.PARTIAL),
        BrainModule(19, "Associative Memory", "Semantic links across saved memories", BrainReadiness.PLANNED),
        BrainModule(20, "Multi-Agent Intelligence", "Planner, specialist and reviewer passes", BrainReadiness.PARTIAL),
        BrainModule(21, "Strategic Intelligence", "Long-horizon goal planning", BrainReadiness.PLANNED),
        BrainModule(22, "Knowledge Verification", "Optional Gemini Google Search grounding with cited sources; broader verification pending", BrainReadiness.PARTIAL),
        BrainModule(23, "Emotional Intelligence", "Local explicit Bengali/English/Arabic text cues with opt-out; not mood diagnosis", BrainReadiness.PARTIAL),
        BrainModule(24, "Creative Intelligence", "Dedicated creative workflows", BrainReadiness.PLANNED),
        BrainModule(25, "Simulation Intelligence", "Sandboxed what-if simulation", BrainReadiness.PLANNED),
        BrainModule(26, "Human Collaboration", "Approval checkpoints and collaborative workflows", BrainReadiness.PARTIAL),
        BrainModule(27, "Continuous Improvement", "Measured feedback-driven improvement", BrainReadiness.PLANNED),
        BrainModule(28, "System Self-Monitoring", "Android battery, RAM and thermal telemetry", BrainReadiness.PARTIAL),
        BrainModule(29, "Time Intelligence", "Local Android reminders and scheduled notifications", BrainReadiness.PARTIAL),
        BrainModule(30, "Spatial Intelligence", "Spatial and 3D scene understanding", BrainReadiness.PLANNED),
        BrainModule(31, "Scientific Intelligence", "Research and scientific workflows", BrainReadiness.PLANNED),
        BrainModule(32, "Mathematical Intelligence", "Offline arithmetic expression evaluator", BrainReadiness.READY),
        BrainModule(33, "Language Intelligence", "Bengali/English/Arabic speech input selection; broader translation workflows pending", BrainReadiness.PARTIAL),
        BrainModule(34, "Visual Intelligence", "Camera and image understanding", BrainReadiness.PARTIAL),
        BrainModule(35, "Audio Intelligence", "Speech input and text-to-speech", BrainReadiness.PARTIAL),
        BrainModule(36, "Robotics Intelligence", "Robot hardware control integration", BrainReadiness.PLANNED),
        BrainModule(37, "Cybersecurity Intelligence", "Threat analysis and security scanning", BrainReadiness.PLANNED),
        BrainModule(38, "Autonomous Workflow", "Permissioned automation with audit", BrainReadiness.PLANNED),
        BrainModule(39, "Long-Term Goal Management", "Local goal creation, completion and AI context", BrainReadiness.PARTIAL),
        BrainModule(40, "Ethical Decision Intelligence", "Consent, privacy, harm, fairness and safer alternatives review", BrainReadiness.PARTIAL),
        BrainModule(41, "Explainable Intelligence", "Conclusion, supporting criteria, assumptions and limitations in answers", BrainReadiness.PARTIAL),
        BrainModule(42, "Decision Intelligence", "Consistent option criteria, trade-offs and preference-aware recommendations", BrainReadiness.PARTIAL),
        BrainModule(43, "Resource Optimization", "Resource metrics visible; active optimization policies pending", BrainReadiness.PARTIAL),
        BrainModule(44, "Source Grounding Intelligence", "Gemini Search citations and required Search Suggestions; provider-wide source grounding pending", BrainReadiness.PARTIAL),
        BrainModule(45, "Conversation Management", "Conversation organization and topic lifecycle", BrainReadiness.PARTIAL)
    )
}

@Composable
internal fun PoriBrainPanel(state: PoriAvatarState, isOnline: Boolean, memoryCount: Int, activeModuleIds: Set<Int>, systemSnapshot: PoriSystemSnapshot) {
    val activeIds = activeModuleIds + setOf(28) + when (state) {
        PoriAvatarState.LISTENING -> setOf(1, 3, 35)
        PoriAvatarState.THINKING -> setOf(1, 2, 3, 5, 8)
        PoriAvatarState.SPEAKING -> setOf(33, 35)
        PoriAvatarState.IDLE -> emptySet()
    }
    val ready = PoriBrainRegistry.modules.count { it.readiness == BrainReadiness.READY }
    val partial = PoriBrainRegistry.modules.count { it.readiness == BrainReadiness.PARTIAL }
    val planned = PoriBrainRegistry.modules.size - ready - partial
    Column(Modifier.fillMaxWidth().heightIn(max = 360.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("PORI INTELLIGENT BRAIN", color = Color(0xFF80F4EF), fontWeight = FontWeight.Black, fontSize = 13.sp)
        Text("৪৫টি মডিউলের বাস্তবায়ন অবস্থা; শুধু সংশ্লিষ্ট কাজই Active দেখায়", color = Color(0xFFB6C8D2), fontSize = 10.sp)
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Summary("READY", ready, Color(0xFF70F5D0))
            Summary("PARTIAL", partial, Color(0xFFFFC477))
            Summary("PLANNED", planned, Color(0xFF9AA9BC))
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text("NETWORK", color = Color(0xFFB6C8D2), fontSize = 10.sp)
            Text(if (isOnline) "VALIDATED ONLINE" else "OFFLINE • VOICE LOCKED", color = if (isOnline) Color(0xFF70F5D0) else Color(0xFFFF8EAA), fontSize = 10.sp)
        }
        Text("LOCAL SMART MEMORY: $memoryCount", color = Color(0xFF80F4EF), fontSize = 10.sp)
        Text(
            "DEVICE • Battery: ${systemSnapshot.batteryPercent?.let { "$it%" } ?: "N/A"} • RAM free: ${systemSnapshot.availableMemoryMb} MB / ${systemSnapshot.totalMemoryMb} MB",
            color = Color(0xFFB6C8D2), fontSize = 9.sp
        )
        Text(
            "Power saver: ${if (systemSnapshot.powerSaveMode) "ON" else "OFF"} • Low memory: ${if (systemSnapshot.lowMemory) "YES" else "NO"} • Thermal: ${systemSnapshot.thermalStatus}${systemSnapshot.batteryTemperatureC?.let { " • Battery temp: $it°C" } ?: ""}",
            color = Color(0xFF9DB8C9), fontSize = 9.sp
        )
        Divider(color = Color(0xFF29475A))
        PoriBrainRegistry.modules.forEach { module ->
            val active = module.id in activeIds && module.readiness != BrainReadiness.PLANNED
            val label = when {
                active -> "ACTIVE"
                module.readiness == BrainReadiness.READY -> "READY"
                module.readiness == BrainReadiness.PARTIAL -> "PARTIAL"
                else -> "PLANNED"
            }
            val tint = when (label) {
                "ACTIVE", "READY" -> Color(0xFF70F5D0)
                "PARTIAL" -> Color(0xFFFFC477)
                else -> Color(0xFF9AA9BC)
            }
            Row(Modifier.fillMaxWidth().background(Color(0xFF14283D), RoundedCornerShape(8.dp)).padding(9.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text("%02d • %s".format(module.id, module.name), color = Color(0xFFE2F4FF), fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                    Text(module.purpose, color = Color(0xFF9DB8C9), fontSize = 9.sp)
                }
                Text(label, color = tint, fontSize = 8.sp, fontWeight = FontWeight.Bold)
            }
        }
    }
}

@Composable
private fun RowScope.Summary(label: String, count: Int, tint: Color) {
    Column(Modifier.weight(1f).background(Color(0xFF14283D), RoundedCornerShape(8.dp)).padding(8.dp)) {
        Text(count.toString(), color = tint, fontSize = 18.sp, fontWeight = FontWeight.Black)
        Text(label, color = Color(0xFFB6C8D2), fontSize = 8.sp)
    }
}
