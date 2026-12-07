package com.poriai.app

import android.content.Context
import android.opengl.GLSurfaceView
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

internal enum class PoriAvatarState { IDLE, LISTENING, THINKING, SPEAKING }

/** Native OpenGL ES 2.0 procedural 3D PORI fairy. Original character design. */
@Composable
internal fun PoriFairyAvatar(
    modifier: Modifier = Modifier,
    state: PoriAvatarState = PoriAvatarState.IDLE,
    mouthOpen: Float = 0f,
    size: Dp = 124.dp
) {
    val context = LocalContext.current
    val surface = remember(context) {
        GLSurfaceView(context).apply {
            setEGLContextClientVersion(2)
            val fairyRenderer = PoriFairy3DRenderer()
            setRenderer(fairyRenderer)
            renderMode = GLSurfaceView.RENDERMODE_CONTINUOUSLY
            renderer = fairyRenderer
        }
    }
    val renderer = remember(surface) { surface.renderer }
    renderer.setState(state)
    renderer.setMouthOpen(mouthOpen)
    DisposableEffect(surface) {
        surface.onResume()
        onDispose { surface.onPause() }
    }
    AndroidView(
        factory = { surface },
        modifier = modifier,
        update = {
            renderer.setState(state)
            renderer.setMouthOpen(mouthOpen)
        }
    )
}
