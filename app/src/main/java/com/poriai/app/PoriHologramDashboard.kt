package com.poriai.app

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.cos
import kotlin.math.sin

@Composable
internal fun PoriNavTile(
    symbol: String,
    label: String,
    tint: Color,
    onClick: () -> Unit = {}
) {
    Row(
        modifier = Modifier
            .clickable(onClick = onClick)
            .fillMaxWidth()
            .height(45.dp)
            .clip(RoundedCornerShape(7.dp))
            .background(Brush.horizontalGradient(listOf(tint.copy(alpha = 0.17f), Color(0xFF101B2A))))
            .border(1.dp, tint.copy(alpha = 0.55f), RoundedCornerShape(7.dp))
            .padding(horizontal = 7.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(symbol, color = tint, fontSize = 17.sp, fontWeight = FontWeight.Bold)
        Spacer(Modifier.width(5.dp))
        Text(label, color = Color(0xFFE4F5F7), fontSize = 8.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = 0.3.sp)
    }
}

@Composable
internal fun PoriHologramVisual(state: PoriAvatarState, modifier: Modifier = Modifier) {
    val transition = rememberInfiniteTransition(label = "pori-hologram")
    val pulse by transition.animateFloat(
        initialValue = 0.72f, targetValue = 1.12f,
        animationSpec = infiniteRepeatable(tween(1700, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "pulse"
    )
    val spin by transition.animateFloat(
        initialValue = 0f, targetValue = 360f,
        animationSpec = infiniteRepeatable(tween(14000, easing = androidx.compose.animation.core.LinearEasing)),
        label = "spin"
    )
    val cyan = when (state) {
        PoriAvatarState.LISTENING -> Color(0xFF8DFAFF)
        PoriAvatarState.THINKING -> Color(0xFFB6A4FF)
        PoriAvatarState.SPEAKING -> Color(0xFF66FFE0)
        PoriAvatarState.IDLE -> Color(0xFF62EAF0)
    }
    val status = when (state) {
        PoriAvatarState.LISTENING -> "◉ LISTENING"
        PoriAvatarState.THINKING -> "◌ PROCESSING"
        PoriAvatarState.SPEAKING -> "● PORI IS SPEAKING"
        PoriAvatarState.IDLE -> "● PORI IS READY"
    }
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(18.dp))
            .background(Color(0xFF070D18))
            .border(1.dp, cyan.copy(alpha = 0.7f), RoundedCornerShape(18.dp))
            .padding(7.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
            Text("● HOLO CORE", color = cyan, fontSize = 8.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
        }
        Canvas(Modifier.weight(1f).fillMaxWidth()) {
            val cx = size.width * 0.5f
            val cy = size.height * 0.49f
            val unit = size.minDimension
            drawRect(
                brush = Brush.radialGradient(
                    colors = listOf(cyan.copy(alpha = 0.19f * pulse), Color.Transparent),
                    center = Offset(cx, cy), radius = unit * 0.52f
                ),
                size = size
            )
            for (ring in 0..3) {
                val radius = unit * (0.19f + ring * 0.075f)
                drawCircle(
                    color = cyan.copy(alpha = 0.16f + ring * 0.045f),
                    radius = radius,
                    center = Offset(cx, cy),
                    style = Stroke(width = if (ring == 0) 1.8.dp.toPx() else 0.8.dp.toPx())
                )
            }
            // Rotating orbital scan marks.
            for (i in 0 until 22) {
                val angle = Math.toRadians((i * 16.36f + spin).toDouble())
                val r = unit * (0.31f + (i % 3) * 0.025f)
                val p = Offset(cx + cos(angle).toFloat() * r, cy + sin(angle).toFloat() * r)
                drawCircle(cyan.copy(alpha = 0.35f + (i % 4) * 0.12f), radius = (1.1f + (i % 3) * 0.5f).dp.toPx(), center = p)
            }
            // Abstract living hologram silhouette, built from luminous flowing contours.
            val silhouette = Path().apply {
                moveTo(cx - unit * 0.22f, cy + unit * 0.19f)
                cubicTo(cx - unit * 0.31f, cy + unit * 0.02f, cx - unit * 0.16f, cy - unit * 0.12f, cx - unit * 0.10f, cy - unit * 0.22f)
                cubicTo(cx - unit * 0.03f, cy - unit * 0.36f, cx + unit * 0.12f, cy - unit * 0.31f, cx + unit * 0.19f, cy - unit * 0.18f)
                cubicTo(cx + unit * 0.32f, cy - unit * 0.02f, cx + unit * 0.29f, cy + unit * 0.12f, cx + unit * 0.20f, cy + unit * 0.21f)
                cubicTo(cx + unit * 0.08f, cy + unit * 0.29f, cx - unit * 0.10f, cy + unit * 0.29f, cx - unit * 0.22f, cy + unit * 0.19f)
            }
            drawPath(silhouette, cyan.copy(alpha = 0.15f), style = Stroke(width = unit * 0.12f, cap = StrokeCap.Round))
            drawPath(silhouette, Color(0xFFBFFFFF).copy(alpha = 0.75f), style = Stroke(width = unit * 0.018f, cap = StrokeCap.Round))
            for (layer in 0..8) {
                val y = cy - unit * 0.22f + layer * unit * 0.052f
                val width = unit * (0.17f + 0.055f * sin(layer * 0.55f + spin / 40f))
                drawLine(cyan.copy(alpha = 0.15f + 0.055f * (layer % 3)), Offset(cx - width, y), Offset(cx + width, y), strokeWidth = 0.7.dp.toPx())
            }
            drawCircle(Color.White.copy(alpha = 0.85f), radius = 2.dp.toPx(), center = Offset(cx + unit * 0.07f, cy - unit * 0.07f))
        }
        Text(status, color = cyan, fontSize = 9.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
    }
}
