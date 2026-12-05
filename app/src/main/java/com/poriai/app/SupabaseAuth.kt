package com.poriai.app

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

data class AuthSession(
    val accessToken: String,
    val refreshToken: String,
    val expiresIn: Long
)

object SupabaseAuth {
    private const val BASE_URL = BuildConfig.SUPABASE_URL
    private const val PUBLISHABLE_KEY = BuildConfig.SUPABASE_PUBLISHABLE_KEY

    suspend fun sendEmailOtp(email: String): String = withContext(Dispatchers.IO) {
        request("/auth/v1/otp", JSONObject().put("email", email).put("create_user", true))
        "যাচাইকরণ কোড পাঠানোর অনুরোধ গ্রহণ করা হয়েছে। ইনবক্স ও Spam ফোল্ডার দেখো।"
    }

    suspend fun verifyEmailOtp(email: String, token: String): AuthSession = withContext(Dispatchers.IO) {
        parseSession(request("/auth/v1/verify", JSONObject().put("email", email).put("token", token).put("type", "email")))
    }

    suspend fun refreshSession(refreshToken: String): AuthSession = withContext(Dispatchers.IO) {
        parseSession(request("/auth/v1/token?grant_type=refresh_token", JSONObject().put("refresh_token", refreshToken)))
    }

    private fun parseSession(json: JSONObject): AuthSession {
        val access = json.optString("access_token")
        val refresh = json.optString("refresh_token")
        if (access.isBlank() || refresh.isBlank()) {
            throw IllegalStateException("Supabase বৈধ সেশন ফেরত দেয়নি। আবার সাইন ইন করো।")
        }
        return AuthSession(access, refresh, json.optLong("expires_in", 3600L))
    }

    private fun request(path: String, body: JSONObject): JSONObject {
        val connection = (URL(BASE_URL + path).openConnection() as HttpURLConnection).apply {
            requestMethod = "POST"
            connectTimeout = 15000
            readTimeout = 15000
            doOutput = true
            setRequestProperty("apikey", PUBLISHABLE_KEY)
            setRequestProperty("Content-Type", "application/json")
            setRequestProperty("Accept", "application/json")
        }
        return try {
            connection.outputStream.use { it.write(body.toString().toByteArray(Charsets.UTF_8)) }
            val status = connection.responseCode
            val stream = if (status in 200..299) connection.inputStream else connection.errorStream
            val raw = stream?.bufferedReader()?.use { it.readText() }.orEmpty()
            val json = if (raw.isBlank()) JSONObject() else JSONObject(raw)
            if (status !in 200..299) {
                val message = json.optString("msg").ifBlank { json.optString("message") }
                    .ifBlank { json.optString("error_description") }
                    .ifBlank { "অনুরোধ ব্যর্থ হয়েছে (HTTP $status)।" }
                throw IllegalStateException(message)
            }
            json
        } finally {
            connection.disconnect()
        }
    }
}
