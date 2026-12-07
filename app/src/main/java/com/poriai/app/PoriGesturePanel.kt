package com.poriai.app

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.os.SystemClock
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.google.mediapipe.framework.image.BitmapImageBuilder
import com.google.mediapipe.tasks.core.BaseOptions
import com.google.mediapipe.tasks.vision.core.RunningMode
import com.google.mediapipe.tasks.vision.gesturerecognizer.GestureRecognizer
import com.google.mediapipe.tasks.vision.gesturerecognizer.GestureRecognizerResult
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.net.URL
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicLong
import java.util.concurrent.atomic.AtomicReference

private const val PORI_GESTURE_MODEL_URL =
    "https://storage.googleapis.com/mediapipe-models/gesture_recognizer/gesture_recognizer/float16/1/gesture_recognizer.task"

/** Camera is only bound while this panel is visible and permission is granted. */
@Composable
internal fun PoriGesturePanel(onGesture: (String) -> Unit) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    var cameraGranted by remember {
        mutableStateOf(ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED)
    }
    var enabled by remember { mutableStateOf(false) }
    var status by remember { mutableStateOf("ক্যামেরা বন্ধ — চালু করতে অনুমতি দাও") }
    var detected by remember { mutableStateOf("কোনো gesture শনাক্ত হয়নি") }
    var recognizer by remember { mutableStateOf<GestureRecognizer?>(null) }
    var modelReady by remember { mutableStateOf(false) }
    val executor = remember { Executors.newSingleThreadExecutor() }
    val latestOnGesture by rememberUpdatedState(onGesture)
    val lastGesture = remember { AtomicReference("") }
    val lastActionAt = remember { AtomicLong(0L) }
    val permissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
        cameraGranted = it
        if (!it) status = "ক্যামেরার অনুমতি দেওয়া হয়নি"
    }

    LaunchedEffect(Unit) {
        try {
            val model = withContext(Dispatchers.IO) { downloadGestureModel(context) }
            recognizer = GestureRecognizer.createFromOptions(
                context,
                GestureRecognizer.GestureRecognizerOptions.builder()
                    .setBaseOptions(BaseOptions.builder().setModelAssetPath(model.absolutePath).build())
                    .setRunningMode(RunningMode.LIVE_STREAM)
                    .setResultListener { result: GestureRecognizerResult, _ ->
                        val top = result.gestures().firstOrNull()?.firstOrNull()
                        detected = if (top == null) {
                            lastGesture.set("")
                            "হাত দেখা যাচ্ছে না"
                        } else {
                            val name = top.categoryName()
                            val now = SystemClock.elapsedRealtime()
                            if (name != lastGesture.get() && now - lastActionAt.get() > 900L) {
                                lastGesture.set(name)
                                lastActionAt.set(now)
                                latestOnGesture(name)
                            }
                            "${name} • ${(top.score() * 100).toInt()}%"
                        }
                    }
                    .setErrorListener { error -> status = "Gesture error: ${error.message}" }
                    .build()
            )
            modelReady = true
            status = "Gesture engine প্রস্তুত"
        } catch (error: Exception) {
            status = "Gesture model প্রস্তুত করা যায়নি: ${error.message ?: "network error"}"
        }
    }

    val latestRecognizer by rememberUpdatedState(recognizer)
    DisposableEffect(Unit) {
        onDispose {
            unbindGestureCamera(context)
            latestRecognizer?.close()
            executor.shutdown()
        }
    }

    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = Color(0xFF0B1724)),
        shape = RoundedCornerShape(14.dp)
    ) {
        Column(Modifier.fillMaxWidth().padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("GESTURE VISION", color = Color(0xFF78F3EC), fontSize = 13.sp)
            Text(status, color = Color(0xFFCADDE5), fontSize = 11.sp)
            Text("Detected: $detected", color = Color(0xFF78F3EC), fontSize = 14.sp)
            Text("Thumbs up: voice ON • Fist: voice OFF • Open palm: stop Live • Victory: back to chat",
                color = Color(0xFF91A9B8), fontSize = 10.sp)
            if (!enabled) {
                Button(onClick = {
                    if (!cameraGranted) permissionLauncher.launch(Manifest.permission.CAMERA)
                    else if (modelReady) enabled = true
                }, enabled = modelReady || !cameraGranted) {
                    Text(if (!cameraGranted) "ক্যামেরার অনুমতি দাও" else "Gesture Camera চালু")
                }
            } else {
                AndroidView(
                    modifier = Modifier.fillMaxWidth().height(220.dp),
                    factory = { ctx ->
                        val previewView = PreviewView(ctx).apply {
                            scaleType = PreviewView.ScaleType.FILL_CENTER
                        }
                        bindGestureCamera(
                            context = ctx,
                            previewView = previewView,
                            lifecycleOwner = lifecycleOwner,
                            executor = executor,
                            recognizer = recognizer,
                            onStatus = { status = it }
                        )
                        previewView
                    },
                    update = { }
                )
                Button(onClick = { enabled = false; unbindGestureCamera(context); status = "ক্যামেরা বন্ধ" }) { Text("ক্যামেরা বন্ধ করো") }
            }
            Text("ক্যামেরা শুধু এই প্যানেল চালু করলে কাজ করে। শনাক্তকরণ ফোনেই হয়; কোনো ছবি সংরক্ষণ বা আপলোড করা হয় না।",
                color = Color(0xFF91A9B8), fontSize = 10.sp)
        }
    }

    LaunchedEffect(enabled, cameraGranted, modelReady) {
        if (enabled && cameraGranted && modelReady) status = "ক্যামেরা gesture শনাক্ত করছে"
    }
}

private fun downloadGestureModel(context: Context): File {
    val file = File(context.filesDir, "pori_gesture_recognizer.task")
    if (file.exists() && file.length() > 1_000_000) return file
    val temp = File(context.filesDir, "pori_gesture_recognizer.download")
    URL(PORI_GESTURE_MODEL_URL).openConnection().apply {
        connectTimeout = 20_000
        readTimeout = 60_000
    }.getInputStream().use { input ->
        temp.outputStream().use { output -> input.copyTo(output) }
    }
    check(temp.length() > 1_000_000) { "Model download incomplete" }
    if (!temp.renameTo(file)) {
        temp.copyTo(file, overwrite = true)
        temp.delete()
    }
    return file
}

private fun bindGestureCamera(
    context: Context,
    previewView: PreviewView,
    lifecycleOwner: androidx.lifecycle.LifecycleOwner,
    executor: java.util.concurrent.ExecutorService,
    recognizer: GestureRecognizer?,
    onStatus: (String) -> Unit
) {
    val providerFuture = ProcessCameraProvider.getInstance(context)
    providerFuture.addListener({
        try {
            val provider = providerFuture.get()
            val preview = Preview.Builder().build().also { it.setSurfaceProvider(previewView.surfaceProvider) }
            val analysis = ImageAnalysis.Builder()
                .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                .setOutputImageFormat(ImageAnalysis.OUTPUT_IMAGE_FORMAT_RGBA_8888)
                .build()
            val lastFrame = AtomicLong(0L)
            analysis.setAnalyzer(executor) { image ->
                try {
                    val bitmap = Bitmap.createBitmap(image.width, image.height, Bitmap.Config.ARGB_8888)
                    bitmap.copyPixelsFromBuffer(image.planes[0].buffer)
                    val mpImage = BitmapImageBuilder(bitmap).build()
                    recognizer?.recognizeAsync(mpImage, SystemClock.uptimeMillis())
                    mpImage.close()
                    bitmap.recycle()
                    lastFrame.set(SystemClock.uptimeMillis())
                } catch (error: Exception) {
                    onStatus("Frame analyze error: ${error.message}")
                } finally {
                    image.close()
                }
            }
            provider.unbindAll()
            provider.bindToLifecycle(lifecycleOwner, CameraSelector.DEFAULT_FRONT_CAMERA, preview, analysis)
        } catch (error: Exception) {
            onStatus("ক্যামেরা চালু করা যায়নি: ${error.message ?: "unknown"}")
        }
    }, ContextCompat.getMainExecutor(context))
}

private fun unbindGestureCamera(context: Context) {
    runCatching {
        val future = ProcessCameraProvider.getInstance(context)
        future.addListener({ runCatching { future.get().unbindAll() } }, ContextCompat.getMainExecutor(context))
    }
}
