package com.poriai.app

import android.graphics.Bitmap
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
    var status by remember { mutableStateOf("ক্যামেরা দিয়ে ছবি তোলো, তারপর OCR বা AI দৃশ্য বিশ্লেষণ চালাও।") }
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
    if (confirmSceneUpload) {
        AlertDialog(
            onDismissRequest = { confirmSceneUpload = false },
            title = { Text("ক্যামেরার ছবি AI-তে পাঠাবে?") },
            text = { Text("দৃশ্য বিশ্লেষণের জন্য ক্যামেরায় তোলা ছবিটি তোমার নির্বাচিত AI provider-এ পাঠানো হবে। সংবেদনশীল ছবি হলে বাতিল করো।") },
            confirmButton = { TextButton(onClick = { confirmSceneUpload = false; bitmap?.let(onSceneQuestion) }) { Text("পাঠাও ও বিশ্লেষণ করো") } },
            dismissButton = { TextButton(onClick = { confirmSceneUpload = false }) { Text("বাতিল") } }
        )
    }
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(if (analysisPrompt == null) "PORI VISION • OCR + SCENE" else "PORI EMOTION CHECK • CAMERA PHOTO", color = androidx.compose.ui.graphics.Color(0xFF78F3EC), fontSize = 13.sp)
        if (analysisPrompt != null) Text("শুধু ছবিতে দৃশ্যমান অভিব্যক্তি বর্ণনা করা হবে; প্রকৃত মনের অবস্থা নিশ্চিত করা হবে না।", fontSize = 10.sp)
        Text(status, fontSize = 11.sp)
        Button(onClick = { cameraPicker.launch(null) }, enabled = !busy) { Text("ক্যামেরা দিয়ে ছবি") }
        bitmap?.let { image ->
            Image(image.asImageBitmap(), contentDescription = "ক্যামেরায় তোলা ছবি", modifier = Modifier.fillMaxWidth().heightIn(max = 220.dp))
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
            Text("দ্রষ্টব্য: OCR এই ডিভাইসে হয়। AI দৃশ্য বিশ্লেষণের জন্য ক্যামেরার ছবির কনটেন্ট AI provider-এ পাঠানোর আগে নিশ্চিত হওয়া প্রয়োজন।", fontSize = 10.sp)
        }
    }
}
