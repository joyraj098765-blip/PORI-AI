package com.poriai.app

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.keyframes
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

internal enum class PoriAvatarState { IDLE, LISTENING, THINKING, SPEAKING }

/**
 * Original PORI fairy illustration: silver hair, violet eyes and a lilac aura.
 * This is a native animated 2D Compose character, not an official Re:Zero asset
 * or a full 3D/lip-sync model.
 */
@Composable
internal fun PoriFairyAvatar(
    modifier: Modifier = Modifier,
    state: PoriAvatarState = PoriAvatarState.IDLE,
    size: Dp = 104.dp
) {
    val motion = rememberInfiniteTransition(label = "pori_fairy_motion")
    val floatY by motion.animateFloat(
        initialValue = -2.5f, targetValue = 2.5f,
        animationSpec = infiniteRepeatable(tween(1900), RepeatMode.Reverse),
        label = "fairy_float"
    )
    val aura by motion.animateFloat(
        initialValue = 0.78f, targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(if (state == PoriAvatarState.LISTENING) 520 else 1450), RepeatMode.Reverse),
        label = "fairy_aura"
    )
    val blink by motion.animateFloat(
        initialValue = 1f, targetValue = 0.08f,
        animationSpec = infiniteRepeatable(
            animation = keyframes {
                durationMillis = 3100
                1f at 0
                1f at 2700
                0.08f at 2780
                1f at 2870
                1f at 3100
            }
        ),
        label = "fairy_blink"
    )
    val auraColor = when (state) {
        PoriAvatarState.LISTENING -> Color(0xFF69D8FF)
        PoriAvatarState.THINKING -> Color(0xFFC59AFF)
        PoriAvatarState.SPEAKING -> Color(0xFFFFA8E7)
        PoriAvatarState.IDLE -> Color(0xFFB69AFF)
    }

    Canvas(modifier = modifier.size(size)) {
        val w = this.size.width
        val h = this.size.height
        val cx = w * 0.5f
        val cy = h * 0.49f + floatY
        val unit = w / 120f

        // Soft magical halo and state ring.
        drawCircle(
            brush = Brush.radialGradient(
                listOf(auraColor.copy(alpha = 0.42f * aura), auraColor.copy(alpha = 0.12f), Color.Transparent),
                center = Offset(cx, cy), radius = w * 0.49f
            ),
            radius = w * 0.49f,
            center = Offset(cx, cy)
        )
        drawCircle(
            color = auraColor.copy(alpha = if (state == PoriAvatarState.IDLE) 0.32f else 0.82f),
            radius = w * (0.435f + 0.012f * aura),
            center = Offset(cx, cy),
            style = Stroke(width = 1.4f * unit)
        )

        // Tiny orbiting fairy lights.
        val orbit = listOf(
            Offset(cx - 39f * unit, cy - 27f * unit),
            Offset(cx + 40f * unit, cy - 17f * unit),
            Offset(cx + 31f * unit, cy + 35f * unit),
            Offset(cx - 37f * unit, cy + 34f * unit)
        )
        orbit.forEachIndexed { index, point ->
            val alpha = if (state == PoriAvatarState.THINKING) 0.95f else 0.55f
            drawCircle(auraColor.copy(alpha = alpha), radius = (2.1f + index % 2) * unit, center = point)
        }

        // Back hair and shoulders.
        drawOval(
            brush = Brush.linearGradient(listOf(Color(0xFFFAF7FF), Color(0xFF9C8BCB), Color(0xFF5E527F))),
            topLeft = Offset(cx - 31f * unit, cy - 39f * unit),
            size = Size(62f * unit, 83f * unit)
        )
        drawOval(
            brush = Brush.linearGradient(listOf(Color(0xFFFFF9FF), Color(0xFFD8C9F4), Color(0xFF9D86C8))),
            topLeft = Offset(cx - 27f * unit, cy + 23f * unit),
            size = Size(54f * unit, 28f * unit)
        )

        // Face.
        drawOval(
            brush = Brush.linearGradient(
                listOf(Color(0xFFFFF1EA), Color(0xFFF5D9D9), Color(0xFFE8C7D9)),
                start = Offset(cx, cy - 28f * unit),
                end = Offset(cx, cy + 33f * unit)
            ),
            topLeft = Offset(cx - 23f * unit, cy - 34f * unit),
            size = Size(46f * unit, 59f * unit)
        )

        // Long front locks frame the face.
        val leftLock = Path().apply {
            moveTo(cx - 24f * unit, cy - 31f * unit)
            cubicTo(cx - 38f * unit, cy - 9f * unit, cx - 29f * unit, cy + 20f * unit, cx - 34f * unit, cy + 42f * unit)
            cubicTo(cx - 18f * unit, cy + 30f * unit, cx - 16f * unit, cy + 2f * unit, cx - 18f * unit, cy - 26f * unit)
            close()
        }
        val rightLock = Path().apply {
            moveTo(cx + 22f * unit, cy - 30f * unit)
            cubicTo(cx + 37f * unit, cy - 6f * unit, cx + 28f * unit, cy + 20f * unit, cx + 34f * unit, cy + 39f * unit)
            cubicTo(cx + 17f * unit, cy + 30f * unit, cx + 16f * unit, cy + 1f * unit, cx + 18f * unit, cy - 25f * unit)
            close()
        }
        val hairBrush = Brush.linearGradient(listOf(Color(0xFFFFFFFF), Color(0xFFDCD4F0), Color(0xFF9A8ABF)))
        drawPath(leftLock, hairBrush)
        drawPath(rightLock, hairBrush)

        // Fringe and crown.
        val fringe = Path().apply {
            moveTo(cx - 25f * unit, cy - 25f * unit)
            cubicTo(cx - 19f * unit, cy - 49f * unit, cx + 17f * unit, cy - 48f * unit, cx + 26f * unit, cy - 24f * unit)
            cubicTo(cx + 12f * unit, cy - 30f * unit, cx + 9f * unit, cy - 13f * unit, cx + 1f * unit, cy - 20f * unit)
            cubicTo(cx - 7f * unit, cy - 10f * unit, cx - 12f * unit, cy - 21f * unit, cx - 25f * unit, cy - 25f * unit)
            close()
        }
        drawPath(fringe, hairBrush)
        drawLine(Color.White.copy(alpha = 0.75f), Offset(cx - 18f * unit, cy - 31f * unit), Offset(cx - 5f * unit, cy - 39f * unit), 1.2f * unit)

        // Violet eyes, blinking naturally.
        val eyeY = cy - 1f * unit
        listOf(-10f, 10f).forEach { dx ->
            drawOval(
                color = Color(0xFF554078),
                topLeft = Offset(cx + (dx - 3.3f) * unit, eyeY - 3.6f * unit * blink),
                size = Size(6.6f * unit, 7.2f * unit * blink)
            )
            drawCircle(Color(0xFFC9A9FF), radius = 1.45f * unit, center = Offset(cx + (dx - 1f) * unit, eyeY - 1.4f * unit))
            drawCircle(Color.White, radius = 0.85f * unit, center = Offset(cx + (dx + 1f) * unit, eyeY + 1.2f * unit))
        }

        // Blush and a small friendly smile.
        drawCircle(Color(0xFFE99BAF).copy(alpha = 0.35f), 3f * unit, Offset(cx - 16f * unit, cy + 10f * unit))
        drawCircle(Color(0xFFE99BAF).copy(alpha = 0.35f), 3f * unit, Offset(cx + 16f * unit, cy + 10f * unit))
        val smile = Path().apply {
            moveTo(cx - 4f * unit, cy + 15f * unit)
            quadraticTo(cx, cy + 19f * unit, cx + 4f * unit, cy + 15f * unit)
        }
        drawPath(smile, Color(0xFFB96C8D), style = Stroke(width = 1.4f * unit, cap = StrokeCap.Round))

        // Decorative lilac collar jewel.
        drawCircle(Color(0xFFE9D8FF), radius = 4f * unit, center = Offset(cx, cy + 39f * unit))
        drawCircle(Color(0xFF9B75D8), radius = 2f * unit, center = Offset(cx, cy + 39f * unit))
    }
}
