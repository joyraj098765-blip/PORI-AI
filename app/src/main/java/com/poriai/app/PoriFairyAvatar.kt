package com.poriai.app

import android.opengl.GLSurfaceView
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.compose.foundation.layout.size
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
    val renderer = remember(context) { PoriFairy3DRenderer() }
    val surface = remember(context, renderer) {
        GLSurfaceView(context).apply {
            setEGLContextClientVersion(2)
            setRenderer(renderer)
            renderMode = GLSurfaceView.RENDERMODE_CONTINUOUSLY
        }
    }
    renderer.setState(state)
    renderer.setMouthOpen(mouthOpen)
    DisposableEffect(surface) {
        surface.onResume()
        onDispose { surface.onPause() }
    }
    AndroidView(
        factory = { surface },
        modifier = modifier.size(size),
        update = {
            renderer.setState(state)
            renderer.setMouthOpen(mouthOpen)
        }
    )
}
