package com.poriai.app

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.cos
import kotlin.math.sin
import android.graphics.BitmapFactory
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request

@Composable
internal fun PoriNavTile(
    symbol: String,
    label: String,
    tint: Color,
    onClick: () -> Unit = {}
) {
    Row(
        modifier = Modifier
            .clickable(role = Role.Button, onClick = onClick)
            .semantics { contentDescription = label }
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
        Text(
            label,
            modifier = Modifier.weight(1f),
            color = Color(0xFFE4F5F7),
            fontSize = 6.5.sp,
            lineHeight = 7.sp,
            maxLines = 2,
            fontWeight = FontWeight.ExtraBold,
            letterSpacing = 0.1.sp
        )
    }
}

@Composable
internal fun PoriHologramVisual(state: PoriAvatarState, mouthOpen: Float = 0f, modifier: Modifier = Modifier) {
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
    val context = androidx.compose.ui.platform.LocalContext.current
    var emiliaImage by remember { mutableStateOf<androidx.compose.ui.graphics.ImageBitmap?>(null) }
    LaunchedEffect(Unit) {
        // Show the last successfully downloaded artwork immediately, even when offline.
        val cachedArtwork = withContext(Dispatchers.IO) {
            runCatching {
                val cacheFile = File(context.filesDir, "emilia_hologram_cache.webp")
                if (cacheFile.exists() && cacheFile.length() > 0L) {
                    BitmapFactory.decodeFile(cacheFile.absolutePath)?.asImageBitmap()
                } else null
            }.getOrNull()
        }
        if (cachedArtwork != null) emiliaImage = cachedArtwork

        // Refresh the cache only after a complete, valid image download.
        // Any network failure leaves the previous cached artwork untouched.
        val refreshedArtwork = withContext(Dispatchers.IO) {
            runCatching {
                val client = OkHttpClient.Builder()
                    .connectTimeout(8, java.util.concurrent.TimeUnit.SECONDS)
                    .readTimeout(12, java.util.concurrent.TimeUnit.SECONDS)
                    .callTimeout(20, java.util.concurrent.TimeUnit.SECONDS)
                    .build()
                val request = Request.Builder()
                    .url("https://re-zero-anime.jp/tv/assets/character/c/2a.webp?v2=")
                    .header("User-Agent", "PORI-AI-Android")
                    .build()
                client.newCall(request).execute().use { response ->
                    if (!response.isSuccessful) error("Emilia artwork unavailable")
                    val bytes = response.body?.bytes() ?: error("Empty Emilia artwork")
                    if (bytes.isEmpty() || bytes.size > 12 * 1024 * 1024) error("Invalid Emilia artwork size")
                    val bitmap = BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
                        ?: error("Downloaded Emilia artwork is not a valid image")
                    val cacheFile = File(context.filesDir, "emilia_hologram_cache.webp")
                    val tempFile = File(context.filesDir, "emilia_hologram_cache.tmp")
                    tempFile.writeBytes(bytes)
                    if (!tempFile.renameTo(cacheFile)) {
                        tempFile.copyTo(cacheFile, overwrite = true)
                        tempFile.delete()
                    }
                    bitmap.asImageBitmap()
                }
            }.getOrNull()
        }
        if (refreshedArtwork != null) emiliaImage = refreshedArtwork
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
            Text("● EMILIA HOLO CORE", color = cyan, fontSize = 8.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
        }
        Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
            emiliaImage?.let { artwork ->
                Image(
                    bitmap = artwork,
                    contentDescription = "Official Emilia character artwork hologram",
                    modifier = Modifier.fillMaxHeight().fillMaxWidth(0.88f),
                    contentScale = ContentScale.Fit,
                    alpha = 0.88f,
                    colorFilter = ColorFilter.tint(cyan.copy(alpha = 0.22f), BlendMode.Screen)
                )
            } ?: Text("LOADING ORIGINAL ARTWORK…", color = cyan, fontSize = 8.sp)
            Canvas(Modifier.fillMaxSize()) {
                val cx = size.width * 0.5f
                val cy = size.height * 0.52f
                val unit = size.minDimension
                drawRect(
                    brush = Brush.radialGradient(
                        colors = listOf(cyan.copy(alpha = 0.17f * pulse), Color.Transparent),
                        center = Offset(cx, cy), radius = unit * 0.58f
                    ),
                    size = size
                )
                for (ring in 0..3) {
                    drawCircle(
                        color = cyan.copy(alpha = 0.15f + ring * 0.045f),
                        radius = unit * (0.23f + ring * 0.075f),
                        center = Offset(cx, cy),
                        style = Stroke(width = if (ring == 0) 1.7.dp.toPx() else 0.8.dp.toPx())
                    )
                }
                for (i in 0 until 36) {
                    val angle = Math.toRadians((i * 10f + spin).toDouble())
                    val radius = unit * (0.32f + (i % 3) * 0.035f)
                    val point = Offset(cx + cos(angle).toFloat() * radius, cy + sin(angle).toFloat() * radius)
                    drawCircle(
                        color = cyan.copy(alpha = 0.35f + (i % 4) * 0.12f),
                        radius = (1.dp.toPx() + (i % 3) * 0.45.dp.toPx()),
                        center = point
                    )
                }
                for (i in 0 until 110) {
                    val angle = i * 2.39996f + spin / 75f
                    val radius = unit * (0.10f + (i % 19) / 19f * 0.29f)
                    val x = cx + cos(angle).toFloat() * radius
                    val y = cy + sin(angle).toFloat() * radius
                    val shimmer = 0.18f + 0.32f * (0.5f + 0.5f * sin(i * 9.7f + spin / 20f))
                    drawCircle(cyan.copy(alpha = shimmer), radius = (0.7f + (i % 3) * 0.35f).dp.toPx(), center = Offset(x, y))
                }
                val scanY = cy + sin(Math.toRadians(spin.toDouble())).toFloat() * unit * 0.38f
                drawLine(
                    color = cyan.copy(alpha = 0.32f * pulse),
                    start = Offset(size.width * 0.12f, scanY),
                    end = Offset(size.width * 0.88f, scanY),
                    strokeWidth = 0.8.dp.toPx()
                )
            }
        }
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Text(status, color = cyan, fontSize = 9.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
            if (state == PoriAvatarState.SPEAKING) {
                Row(
                    modifier = Modifier.height(13.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    repeat(7) { index ->
                        val variation = if (index % 2 == 0) 1f else 0.62f
                        Box(
                            modifier = Modifier
                                .width(2.dp)
                                .height((2.5f + mouthOpen.coerceIn(0f, 1f) * 10f * variation).dp)
                                .clip(RoundedCornerShape(2.dp))
                                .background(cyan.copy(alpha = 0.55f + mouthOpen.coerceIn(0f, 1f) * 0.45f))
                        )
                    }
                }
            }
        }
    }
}
