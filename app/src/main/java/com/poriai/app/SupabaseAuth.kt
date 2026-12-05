package com.poriai.app

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

object SupabaseAuth {
    private const val BASE_URL = BuildConfig.SUPABASE_URL
    private const val PUBLISHABLE_KEY = BuildConfig.SUPABASE_PUBLISHABLE_KEY

    suspend fun sendEmailOtp(email: String): String = withContext(Dispatchers.IO) {
        request("/auth/v1/otp", JSONObject().put("email", email).put("create_user", true))
        "যাচাইকরণ কোড পাঠানোর অনুরোধ গ্রহণ করা হয়েছে। ইনবক্স ও Spam ফোল্ডার দেখো।"
    }

    suspend fun verifyEmailOtp(email: String, token: String): String = withContext(Dispatchers.IO) {
        val response = request("/auth/v1/verify", JSONObject().put("email", email).put("token", token).put("type", "email"))
        if (response.optString("access_token").isBlank()) {
            throw IllegalStateException("Supabase কোনো বৈধ সেশন ফেরত দেয়নি।")
        }
        // Initial milestone: token is not persisted. Encrypted refresh-token storage and renewal
        // must be completed before production release.
        "সফলভাবে যাচাই হয়েছে"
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
        } finally { connection.disconnect() }
    }
}
