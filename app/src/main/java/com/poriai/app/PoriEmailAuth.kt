package com.poriai.app

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.Button
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.spec.GCMParameterSpec

private object PoriEmailAuth {
    private const val BASE_URL = "https://daoiswozzfjoglxngmpe.supabase.co"
    private const val PUBLISHABLE_KEY = "sb_publishable_piaIxKYfjjEOZLRWFlu2BA_b1rzMKDX"
    private const val PREFS = "pori_auth_secure"
    private const val ALIAS = "pori_auth_aes_key"
    private val client = OkHttpClient()

    fun signedInEmail(context: Context): String? = decrypt(context, "session_email")?.takeIf { it.isNotBlank() }

    suspend fun sendOtp(email: String): String = withContext(Dispatchers.IO) {
        val body = JSONObject().put("email", email).put("create_user", true)
            .toString().toRequestBody("application/json".toMediaType())
        val request = Request.Builder().url("$BASE_URL/auth/v1/otp")
            .header("apikey", PUBLISHABLE_KEY).header("Content-Type", "application/json").post(body).build()
        client.newCall(request).execute().use { response ->
            if (!response.isSuccessful) error(authError(response))
            "ইমেইলে OTP পাঠানো হয়েছে। ইনবক্স ও Spam ফোল্ডার দেখো।"
        }
    }

    suspend fun verifyOtp(context: Context, email: String, token: String): String = withContext(Dispatchers.IO) {
        val body = JSONObject().put("email", email).put("token", token).put("type", "email")
            .toString().toRequestBody("application/json".toMediaType())
        val request = Request.Builder().url("$BASE_URL/auth/v1/verify")
            .header("apikey", PUBLISHABLE_KEY).header("Content-Type", "application/json").post(body).build()
        client.newCall(request).execute().use { response ->
            val raw = response.body?.string().orEmpty()
            if (!response.isSuccessful) {
                val message = runCatching { JSONObject(raw).optString("msg").ifBlank { JSONObject(raw).optString("message") } }.getOrNull()
                error(message?.takeIf { it.isNotBlank() } ?: "OTP যাচাই করা যায়নি (HTTP ${response.code})")
            }
            val json = JSONObject(raw)
            val refreshToken = json.optString("refresh_token")
            val accessToken = json.optString("access_token")
            if (refreshToken.isBlank() || accessToken.isBlank()) error("লগইন সেশন পাওয়া যায়নি।")
            encrypt(context, "session_email", email)
            encrypt(context, "refresh_token", refreshToken)
            encrypt(context, "access_token", accessToken)
            "ইমেইল যাচাই সফল। এখন Cloud Backup চালু করতে পারো।"
        }
    }


    /**
     * Explicit, additive cloud backup. Local memories are never deleted by this operation.
     * Rows are protected by Supabase RLS and tied to the authenticated user.
     */
    suspend fun backupMemories(context: Context, memories: List<String>): String = withContext(Dispatchers.IO) {
        val (accessToken, user) = authenticatedUser(context)
        val userId = user.optString("id").takeIf { it.isNotBlank() } ?: error("Supabase user ID পাওয়া যায়নি।")
        val payload = org.json.JSONArray()
        memories.map { it.trim() }.filter { it.isNotBlank() }.distinct().take(100).forEach { memory ->
            payload.put(JSONObject().put("user_id", userId).put("content", memory.take(500)))
        }
        if (payload.length() == 0) return@withContext "লোকাল মেমোরিতে ব্যাকআপ করার মতো কোনো তথ্য নেই।"
        val request = Request.Builder()
            .url("$BASE_URL/rest/v1/pori_memories?on_conflict=user_id,content")
            .header("apikey", PUBLISHABLE_KEY)
            .header("Authorization", "Bearer $accessToken")
            .header("Content-Type", "application/json")
            .header("Prefer", "resolution=merge-duplicates,return=minimal")
            .post(payload.toString().toRequestBody("application/json".toMediaType()))
            .build()
        val (status, body) = executeRaw(request)
        if (status !in 200..299) error(postgrestError(status, body))
        "${payload.length()}টি স্মৃতি নিরাপদে Cloud Backup-এ সংরক্ষণ করা হয়েছে। ফোনের লোকাল স্মৃতি অক্ষত আছে।"
    }

    /** Restore is also user-initiated and merges with local memories; it never clears local data. */
    suspend fun restoreMemories(context: Context): List<String> = withContext(Dispatchers.IO) {
        val (accessToken, _) = authenticatedUser(context)
        val request = Request.Builder()
            .url("$BASE_URL/rest/v1/pori_memories?select=content&order=created_at.desc&limit=100")
            .header("apikey", PUBLISHABLE_KEY)
            .header("Authorization", "Bearer $accessToken")
            .get()
            .build()
        val (status, body) = executeRaw(request)
        if (status !in 200..299) error(postgrestError(status, body))
        val rows = org.json.JSONArray(body)
        buildList {
            for (index in 0 until rows.length()) {
                rows.optJSONObject(index)?.optString("content")?.trim()
                    ?.takeIf { it.isNotBlank() }?.let(::add)
            }
        }.distinct().take(100)
    }

    private fun authenticatedUser(context: Context): Pair<String, JSONObject> {
        var accessToken = decrypt(context, "access_token")
            ?.takeIf { it.isNotBlank() } ?: error("Cloud Backup ব্যবহারের আগে আবার লগইন করো।")
        fun fetchUser(token: String): Pair<Int, String> {
            val request = Request.Builder().url("$BASE_URL/auth/v1/user")
                .header("apikey", PUBLISHABLE_KEY)
                .header("Authorization", "Bearer $token")
                .get().build()
            return executeRaw(request)
        }
        var (status, body) = fetchUser(accessToken)
        if (status == 401) {
            val refreshToken = decrypt(context, "refresh_token")
                ?.takeIf { it.isNotBlank() } ?: error("লগইন সেশনের মেয়াদ শেষ। আবার OTP দিয়ে লগইন করো।")
            val refreshBody = JSONObject().put("refresh_token", refreshToken)
                .toString().toRequestBody("application/json".toMediaType())
            val refreshRequest = Request.Builder().url("$BASE_URL/auth/v1/token?grant_type=refresh_token")
                .header("apikey", PUBLISHABLE_KEY)
                .header("Content-Type", "application/json")
                .post(refreshBody).build()
            val (refreshStatus, refreshRaw) = executeRaw(refreshRequest)
            if (refreshStatus !in 200..299) error("লগইন সেশন রিফ্রেশ করা যায়নি। আবার OTP দিয়ে লগইন করো।")
            val session = JSONObject(refreshRaw)
            accessToken = session.optString("access_token")
            val nextRefresh = session.optString("refresh_token")
            if (accessToken.isBlank() || nextRefresh.isBlank()) error("নতুন লগইন সেশন পাওয়া যায়নি।")
            encrypt(context, "access_token", accessToken)
            encrypt(context, "refresh_token", nextRefresh)
            val refreshed = fetchUser(accessToken)
            status = refreshed.first
            body = refreshed.second
        }
        if (status !in 200..299) error(postgrestError(status, body))
        return accessToken to JSONObject(body)
    }

    private fun executeRaw(request: Request): Pair<Int, String> =
        client.newCall(request).execute().use { response ->
            response.code to response.body?.string().orEmpty()
        }

    private fun postgrestError(status: Int, raw: String): String {
        val detail = runCatching {
            val json = JSONObject(raw)
            json.optString("message").ifBlank { json.optString("hint") }
        }.getOrNull().orEmpty()
        return detail.takeIf { it.isNotBlank() }?.take(240)
            ?: "Cloud Backup ব্যর্থ হয়েছে (HTTP $status)। Supabase migration ও account permission যাচাই করো।"
    }

    fun signOut(context: Context) {
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        prefs.edit().clear().apply()
    }

    private fun authError(response: okhttp3.Response): String {
        val raw = response.body?.string().orEmpty()
        val message = runCatching { JSONObject(raw).optString("msg").ifBlank { JSONObject(raw).optString("message") } }.getOrNull()
        return message?.takeIf { it.isNotBlank() } ?: "OTP পাঠানো যায়নি (HTTP ${response.code})"
    }

    private fun keyStore(): KeyStore = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }

    private fun secretKey(): java.security.Key {
        val store = keyStore()
        store.getKey(ALIAS, null)?.let { return it }
        val generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore")
        generator.init(KeyGenParameterSpec.Builder(ALIAS, KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM).setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE).build())
        return generator.generateKey()
    }

    private fun encrypt(context: Context, name: String, value: String) {
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, secretKey())
        val encrypted = cipher.doFinal(value.toByteArray(Charsets.UTF_8))
        val packed = cipher.iv + encrypted
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
            .putString(name, Base64.encodeToString(packed, Base64.NO_WRAP)).apply()
    }

    private fun decrypt(context: Context, name: String): String? = runCatching {
        val encoded = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(name, null) ?: return null
        val packed = Base64.decode(encoded, Base64.NO_WRAP)
        val iv = packed.copyOfRange(0, 12)
        val data = packed.copyOfRange(12, packed.size)
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.DECRYPT_MODE, secretKey(), GCMParameterSpec(128, iv))
        String(cipher.doFinal(data), Charsets.UTF_8)
    }.getOrNull()
}

@Composable
internal fun PoriEmailOtpPanel(memoryStore: PoriMemoryStore) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val scope = rememberCoroutineScope()
    var email by remember { mutableStateOf("") }
    var otp by remember { mutableStateOf("") }
    var signedIn by remember { mutableStateOf(PoriEmailAuth.signedInEmail(context)) }
    var sent by remember { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }
    var status by remember { mutableStateOf("") }
    var cloudBusy by remember { mutableStateOf(false) }

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("EMAIL OTP • CLOUD ACCOUNT")
        if (signedIn != null) {
            Text("লগইন করা আছে: $signedIn")
            Text("Memory ও Chat History ফোনেই থাকবে। Cloud Backup আলাদা করে চালু করতে হবে।")

            Text("লোকাল স্মৃতি স্বয়ংক্রিয়ভাবে আপলোড হয় না। নিচের বোতাম চাপলেই কেবল Cloud Backup বা Restore হবে।")
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(enabled = !busy && !cloudBusy, onClick = {
                    cloudBusy = true
                    status = "Cloud Backup হচ্ছে…"
                    scope.launch {
                        try {
                            status = PoriEmailAuth.backupMemories(context, memoryStore.all())
                        } catch (e: Exception) {
                            status = e.message ?: "Cloud Backup সম্পন্ন হয়নি।"
                        } finally { cloudBusy = false }
                    }
                }) { Text(if (cloudBusy) "অপেক্ষা…" else "স্মৃতি Backup") }
                OutlinedButton(enabled = !busy && !cloudBusy, onClick = {
                    cloudBusy = true
                    status = "Cloud থেকে স্মৃতি ফিরিয়ে আনা হচ্ছে…"
                    scope.launch {
                        try {
                            val restored = PoriEmailAuth.restoreMemories(context)
                            val added = restored.count { memoryStore.remember(it) }
                            status = "${restored.size}টি Cloud স্মৃতি পাওয়া গেছে; ${added}টি নতুন স্মৃতি ফোনে যোগ হয়েছে।"
                        } catch (e: Exception) {
                            status = e.message ?: "Cloud Restore সম্পন্ন হয়নি।"
                        } finally { cloudBusy = false }
                    }
                }) { Text("Restore") }
            }

            OutlinedButton(onClick = {
                PoriEmailAuth.signOut(context)
                signedIn = null
                sent = false
                otp = ""
                status = "লগআউট হয়েছে। লোকাল Memory ও History অক্ষত আছে।"
            }, enabled = !busy) { Text("Sign out") }
        } else {
            OutlinedTextField(value = email, onValueChange = { email = it.trim() }, modifier = Modifier.fillMaxWidth(),
                label = { Text("ইমেইল ঠিকানা") }, singleLine = true)
            if (sent) {
                OutlinedTextField(value = otp, onValueChange = { otp = it.filter(Char::isDigit).take(6) },
                    modifier = Modifier.fillMaxWidth(), label = { Text("৬ সংখ্যার OTP") }, singleLine = true)
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(enabled = !busy && email.contains("@") && (!sent || otp.length == 6), onClick = {
                    busy = true
                    status = if (sent) "OTP যাচাই হচ্ছে…" else "OTP পাঠানো হচ্ছে…"
                    scope.launch {
                        try {
                            status = if (sent) PoriEmailAuth.verifyOtp(context, email, otp).also {
                                signedIn = PoriEmailAuth.signedInEmail(context)
                            } else PoriEmailAuth.sendOtp(email).also { sent = true }
                        } catch (e: Exception) {
                            status = e.message ?: "কাজটি সম্পন্ন হয়নি।"
                        } finally { busy = false }
                    }
                }) { Text(if (busy) "অপেক্ষা…" else if (sent) "OTP যাচাই" else "OTP পাঠাও") }
                if (sent) OutlinedButton(onClick = { sent = false; otp = ""; status = "" }, enabled = !busy) { Text("ইমেইল বদলাও") }
            }
        }
        if (status.isNotBlank()) Text(status)
    }
}
