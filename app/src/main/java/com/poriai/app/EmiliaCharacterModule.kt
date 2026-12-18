package com.poriai.app

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * Modular Emilia character surface.
 *
 * The approved seated anime artwork is the immutable identity reference.
 * The OpenGL avatar below is explicitly an interim motion preview, not a
 * reconstructed production-quality Emilia model.
 */
@Composable
internal fun EmiliaCharacterModule(
    state: PoriAvatarState,
    mouthOpen: Float,
    onStateChange: (PoriAvatarState) -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(9.dp)
    ) {
        Text(
            text = "EMILIA • CHARACTER STUDIO",
            color = Color(0xFFC5A8FF),
            fontSize = 12.sp,
            fontWeight = FontWeight.Bold
        )
        Text(
            text = EmiliaCharacterProfile.identitySummary,
            color = Color(0xFFD9D0F0),
            fontSize = 11.sp
        )
        val context = LocalContext.current
        val hasReviewedEmiliaModel = remember {
            runCatching { context.assets.list("models")?.contains("emilia.glb") == true }
                .getOrDefault(false)
        }
        if (hasReviewedEmiliaModel) {
            EmiliaGlbViewer(modifier = Modifier.fillMaxWidth().height(220.dp))
        } else {
            PoriFairyAvatar(
                modifier = Modifier,
                state = state,
                mouthOpen = mouthOpen,
                size = 220.dp
            )
        }
        Text(
            text = EmiliaCharacterProfile.stateDescription(state),
            color = Color(0xFFB6C8D2),
            fontSize = 10.sp
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(5.dp, Alignment.CenterHorizontally)
        ) {
            listOf(
                PoriAvatarState.IDLE,
                PoriAvatarState.LISTENING,
                PoriAvatarState.THINKING,
                PoriAvatarState.SPEAKING
            ).forEach { option ->
                FilterChip(
                    selected = state == option,
                    onClick = { onStateChange(option) },
                    label = {
                        Text(
                            when (option) {
                                PoriAvatarState.IDLE -> "Idle"
                                PoriAvatarState.LISTENING -> "Listen"
                                PoriAvatarState.THINKING -> "Think"
                                PoriAvatarState.SPEAKING -> "Speak"
                            },
                            fontSize = 10.sp
                        )
                    }
                )
            }
        }
        Text(
            text = "ভিজ্যুয়াল লক: তোমার অনুমোদিত বসে থাকা 2D anime Emilia—রুপালি/ল্যাভেন্ডার চুল, বেগুনি চোখ, সাদা-লিলাক পোশাক। যাচাইকৃত emilia.glb অ্যাসেটে থাকলে SceneView/Filament সেটি রেন্ডার করবে; না থাকলে অস্থায়ী procedural preview দেখাবে।",
            color = Color(0xFF9ABBCB),
            fontSize = 10.sp
        )
        Text(
            text = "এই প্যানেলের state controls preview-এর জন্য। Chat, microphone এবং TTS থেকে আসা live state-ও একই avatar state-এ যুক্ত থাকে।",
            color = Color(0xFF82D7D8),
            fontSize = 9.sp
        )
    }
}

internal object EmiliaCharacterProfile {
    const val canonicalReference = "User-approved seated 2D anime Emilia reference"
    const val identitySummary =
        "Silver/lavender hair • violet eyes • white/lilac outfit • seated reference locked"

    fun stateDescription(state: PoriAvatarState): String = when (state) {
        PoriAvatarState.IDLE -> "Idle • breathing, gentle sway and hair motion"
        PoriAvatarState.LISTENING -> "Listening • attentive head tilt and arm pose"
        PoriAvatarState.THINKING -> "Thinking • head angle and hand-to-face gesture"
        PoriAvatarState.SPEAKING -> "Speaking • TTS-driven mouth movement and gestures"
    }
}
