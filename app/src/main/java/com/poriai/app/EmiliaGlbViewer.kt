package com.poriai.app

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import io.github.sceneview.ModelLoadState
import io.github.sceneview.SceneView
import io.github.sceneview.rememberEngine
import io.github.sceneview.rememberModelLoadState
import io.github.sceneview.rememberModelLoader

/**
 * Production GLB viewport for the approved Emilia asset.
 *
 * The asset is deliberately loaded from app assets, not a remote URL. This
 * keeps the character available offline and avoids unexpected network use.
 * Add the reviewed model at app/src/main/assets/models/emilia.glb only after
 * its source license and app-embedding permission have been verified.
 */
@Composable
internal fun EmiliaGlbViewer(
    modifier: Modifier = Modifier
) {
    val engine = rememberEngine()
    val modelLoader = rememberModelLoader(engine)
    var retry by remember { mutableIntStateOf(0) }
    val state = key(retry) {
        rememberModelLoadState(modelLoader, "models/emilia.glb")
    }

    Box(modifier = modifier, contentAlignment = Alignment.Center) {
        SceneView(
            modifier = Modifier.fillMaxSize(),
            engine = engine,
            modelLoader = modelLoader
        ) {
            if (state is ModelLoadState.Ready) {
                ModelNode(
                    modelInstance = state.instance,
                    scaleToUnits = 1.65f,
                    autoAnimate = true
                )
            }
        }

        when (state) {
            is ModelLoadState.Loading -> CircularProgressIndicator()
            is ModelLoadState.Failed -> {
                Button(onClick = { retry++ }) {
                    Text("মডেল লোড হয়নি — আবার চেষ্টা")
                }
            }
            is ModelLoadState.Ready -> Unit
        }
    }
}
