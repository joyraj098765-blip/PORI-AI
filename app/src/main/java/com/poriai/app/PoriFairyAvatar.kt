package com.poriai.app

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** Lightweight animated in-app fairy placeholder; replaceable by a supplied 3D asset later. */
@Composable
internal fun PoriFairyAvatar(modifier: Modifier = Modifier) {
    val transition = rememberInfiniteTransition(label = "pori_fairy_idle")
    val floatScale = transition.animateFloat(
        initialValue = 0.96f,
        targetValue = 1.04f,
        animationSpec = infiniteRepeatable(tween(1400), RepeatMode.Reverse),
        label = "fairy_breath"
    )
    Box(
        modifier = modifier.size(48.dp).scale(floatScale.value)
            .background(
                Brush.radialGradient(listOf(Color(0xFFDCCBFF), Color(0xFF6042A6))),
                CircleShape
            ),
        contentAlignment = Alignment.Center
    ) {
        Text("🧚‍♀️", fontSize = 26.sp)
    }
}
