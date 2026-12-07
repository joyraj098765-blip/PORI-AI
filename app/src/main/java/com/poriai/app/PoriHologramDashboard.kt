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
            // Human-shaped particle hologram: sampled head, shoulders, torso, arms and legs.
            val particleColor = Color(0xFFBFFFFF)
            fun particle(x: Float, y: Float, seed: Int, scale: Float = 1f) {
                val shimmer = 0.35f + 0.45f * (0.5f + 0.5f * sin(seed * 12.73f + spin / 24f))
                drawCircle(
                    color = cyan.copy(alpha = shimmer),
                    radius = (0.65f + (seed % 4) * 0.38f).dp.toPx() * scale,
                    center = Offset(x, y)
                )
            }
            // Head cloud.
            for (i in 0 until 150) {
                val angle = i * 2.39996f
                val radius = unit * (0.018f + (i % 17) / 17f * 0.073f)
                particle(cx + cos(angle).toFloat() * radius, cy - unit * 0.255f + sin(angle).toFloat() * radius, i)
            }
            // Shoulder/torso/hip cloud sampled as nested ellipses.
            for (i in 0 until 330) {
                val t = i / 330f
                val y = cy - unit * 0.145f + t * unit * 0.47f
                val halfWidth = when {
                    t < 0.18f -> unit * (0.105f + t * 0.62f)
                    t < 0.67f -> unit * (0.205f - (t - 0.18f) * 0.09f)
                    else -> unit * (0.16f - (t - 0.67f) * 0.20f)
                }.coerceAtLeast(unit * 0.07f)
                val phase = i * 2.39996f + spin / 90f
                val x = cx + cos(phase).toFloat() * halfWidth * (0.35f + (i % 7) / 9f)
                val yy = y + sin(phase).toFloat() * unit * 0.012f
                particle(x, yy, i + 170)
            }
            // Arms and legs as tapered particle streams.
            for (i in 0 until 130) {
                val t = i / 130f
                val spread = unit * (0.13f + t * 0.12f)
                val armY = cy - unit * 0.12f + t * unit * 0.30f
                val legY = cy + unit * 0.24f + t * unit * 0.20f
                val jitter = sin(i * 4.1f + spin / 50f) * unit * 0.012f
                particle(cx - spread + jitter, armY, i + 510, 0.9f)
                particle(cx + spread - jitter, armY, i + 650, 0.9f)
                val legSpread = unit * (0.045f + t * 0.085f)
                particle(cx - legSpread + jitter, legY, i + 790, 1.05f)
                particle(cx + legSpread - jitter, legY, i + 930, 1.05f)
            }
            // Fine luminous contour around the particle body.
            val outline = Path().apply {
                moveTo(cx - unit * 0.22f, cy + unit * 0.20f)
                cubicTo(cx - unit * 0.32f, cy + unit * 0.02f, cx - unit * 0.20f, cy - unit * 0.12f, cx - unit * 0.11f, cy - unit * 0.19f)
                cubicTo(cx - unit * 0.07f, cy - unit * 0.34f, cx + unit * 0.09f, cy - unit * 0.34f, cx + unit * 0.12f, cy - unit * 0.19f)
                cubicTo(cx + unit * 0.20f, cy - unit * 0.12f, cx + unit * 0.32f, cy + unit * 0.02f, cx + unit * 0.22f, cy + unit * 0.20f)
                moveTo(cx, cy + unit * 0.19f)
                lineTo(cx - unit * 0.075f, cy + unit * 0.43f)
                moveTo(cx, cy + unit * 0.19f)
                lineTo(cx + unit * 0.075f, cy + unit * 0.43f)
            }
            drawPath(outline, particleColor.copy(alpha = 0.42f), style = Stroke(width = 0.8.dp.toPx()))
            drawCircle(Color.White.copy(alpha = 0.85f), radius = 2.dp.toPx(), center = Offset(cx + unit * 0.07f, cy - unit * 0.07f))
        }
        Text(status, color = cyan, fontSize = 9.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
    }
}
