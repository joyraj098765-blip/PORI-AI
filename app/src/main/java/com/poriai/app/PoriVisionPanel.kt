package com.poriai.app

import android.graphics.Bitmap
import android.graphics.ImageDecoder
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions

@Composable
internal fun PoriVisionPanel(analysisPrompt: String? = null, onSceneQuestion: (Bitmap) -> Unit) {
    val context = LocalContext.current
    var bitmap by remember { mutableStateOf<Bitmap?>(null) }
    var status by remember { mutableStateOf("ছবি বেছে OCR চালাও অথবা AI-কে দৃশ্য বিশ্লেষণ করতে বলো।") }
    var extractedText by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var confirmSceneUpload by remember { mutableStateOf(false) }
    val cameraPicker = rememberLauncherForActivityResult(ActivityResultContracts.TakePicturePreview()) { captured: Bitmap? ->
        if (captured != null) {
            bitmap = captured.copy(Bitmap.Config.ARGB_8888, false)
            extractedText = ""
            status = "ক্যামেরায় তোলা ছবি প্রস্তুত। AI-তে পাঠানোর আগে আলাদা নিশ্চিতকরণ লাগবে।"
        }
    }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri: Uri? ->
        if (uri == null) return@rememberLauncherForActivityResult
        runCatching {
            if (Build.VERSION.SDK_INT >= 28) ImageDecoder.decodeBitmap(ImageDecoder.createSource(context.contentResolver, uri))
            else @Suppress("DEPRECATION") MediaStore.Images.Media.getBitmap(context.contentResolver, uri)
        }.onSuccess { image ->
            bitmap = image.copy(Bitmap.Config.ARGB_8888, false)
            extractedText = ""
            status = "ছবি প্রস্তুত। OCR বা দৃশ্য বিশ্লেষণ নির্বাচন করো।"
        }.onFailure { status = "ছবি খোলা যায়নি: ${it.message}" }
    }
    if (confirmSceneUpload) {
        AlertDialog(
            onDismissRequest = { confirmSceneUpload = false },
            title = { Text("ছবি AI-তে পাঠাবে?") },
            text = { Text("দৃশ্য বিশ্লেষণের জন্য নির্বাচিত ছবিটি তোমার নির্বাচিত AI provider-এ পাঠানো হবে। সংবেদনশীল ছবি হলে বাতিল করো।") },
            confirmButton = { TextButton(onClick = { confirmSceneUpload = false; bitmap?.let(onSceneQuestion) }) { Text("পাঠাও ও বিশ্লেষণ করো") } },
            dismissButton = { TextButton(onClick = { confirmSceneUpload = false }) { Text("বাতিল") } }
        )
    }
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(if (analysisPrompt == null) "PORI VISION • OCR + SCENE" else "PORI EMOTION CHECK • USER-SELECTED PHOTO", color = androidx.compose.ui.graphics.Color(0xFF78F3EC), fontSize = 13.sp)
        if (analysisPrompt != null) Text("শুধু ছবিতে দৃশ্যমান অভিব্যক্তি বর্ণনা করা হবে; প্রকৃত মনের অবস্থা নিশ্চিত করা হবে না।", fontSize = 10.sp)
        Text(status, fontSize = 11.sp)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(onClick = { picker.launch("image/*") }, enabled = !busy) { Text("ছবি নির্বাচন") }
            Button(onClick = { cameraPicker.launch(null) }, enabled = !busy) { Text("ক্যামেরা দিয়ে ছবি") }
        }
        bitmap?.let { image ->
            Image(image.asImageBitmap(), contentDescription = "নির্বাচিত ছবি", modifier = Modifier.fillMaxWidth().heightIn(max = 220.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(enabled = !busy, onClick = {
                    busy = true
                    status = "ছবি থেকে লেখা পড়ছি…"
                    TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)
                        .process(InputImage.fromBitmap(image, 0))
                        .addOnSuccessListener { result ->
                            extractedText = result.text
                            status = if (result.text.isBlank()) "কোনো লেখা পাওয়া যায়নি।" else "OCR সম্পন্ন — ${result.textBlocks.size}টি text block পাওয়া গেছে।"
                            busy = false
                        }
                        .addOnFailureListener { status = "OCR ব্যর্থ: ${it.message}"; busy = false }
                }) { Text("OCR চালাও") }
                Button(enabled = !busy, onClick = { confirmSceneUpload = true }) { Text("AI দৃশ্য বিশ্লেষণ") }
            }
            if (extractedText.isNotBlank()) {
                Text("পড়া লেখা:", fontSize = 12.sp)
                Text(extractedText, fontSize = 12.sp)
            }
            Text("দ্রষ্টব্য: OCR এই ডিভাইসে হয়। AI দৃশ্য বিশ্লেষণের জন্য ছবির কনটেন্ট AI provider-এ পাঠানোর আগে নিশ্চিত হওয়া প্রয়োজন।", fontSize = 10.sp)
        }
    }
}
