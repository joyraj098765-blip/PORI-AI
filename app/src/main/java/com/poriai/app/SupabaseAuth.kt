package com.poriai.app

import android.content.Context
import android.net.Uri
import android.util.Base64
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest
import java.security.SecureRandom

data class AuthSession(
    val accessToken: String,
    val refreshToken: String,
    val expiresIn: Long
)

data class OAuthResult(val email: String, val session: AuthSession)

object SupabaseAuth {
    private const val BASE_URL = BuildConfig.SUPABASE_URL
    private const val PUBLISHABLE_KEY = BuildConfig.SUPABASE_PUBLISHABLE_KEY
    private const val REDIRECT_URI = "poriai://auth/callback"
    private const val PKCE_PREFS = "pori_oauth_pkce"
    private const val VERIFIER_KEY = "facebook_code_verifier"

    fun createFacebookAuthUrl(context: Context): String {
        val random = ByteArray(64).also { SecureRandom().nextBytes(it) }
        val verifier = Base64.encodeToString(random, Base64.URL_SAFE or Base64.NO_PADDING or Base64.NO_WRAP)
        val challengeBytes = MessageDigest.getInstance("SHA-256").digest(verifier.toByteArray(Charsets.US_ASCII))
        val challenge = Base64.encodeToString(challengeBytes, Base64.URL_SAFE or Base64.NO_PADDING or Base64.NO_WRAP)
        context.getSharedPreferences(PKCE_PREFS, Context.MODE_PRIVATE).edit().putString(VERIFIER_KEY, verifier).apply()
        return Uri.parse("$BASE_URL/auth/v1/authorize").buildUpon()
            .appendQueryParameter("provider", "facebook")
            .appendQueryParameter("scopes", "public_profile")
            .appendQueryParameter("redirect_to", REDIRECT_URI)
            .appendQueryParameter("code_challenge", challenge)
            .appendQueryParameter("code_challenge_method", "s256")
            .build().toString()
    }

    suspend fun exchangeFacebookCode(context: Context, code: String): OAuthResult = withContext(Dispatchers.IO) {
        val prefs = context.getSharedPreferences(PKCE_PREFS, Context.MODE_PRIVATE)
        val verifier = prefs.getString(VERIFIER_KEY, null)
            ?: throw IllegalStateException("Facebook লগইন যাচাইয়ের তথ্য পাওয়া যায়নি। আবার চেষ্টা করো।")
        val json = request("/auth/v1/token?grant_type=pkce",
            JSONObject().put("auth_code", code).put("code_verifier", verifier))
        prefs.edit().remove(VERIFIER_KEY).apply()
        val session = parseSession(json)
        val user = getUser(session.accessToken)
        val email = user.optString("email").ifBlank { "facebook:${user.optString("id")}" }
        OAuthResult(email, session)
    }

    private fun getUser(accessToken: String): JSONObject {
        val connection = (URL("$BASE_URL/auth/v1/user").openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = 15000
            readTimeout = 15000
            setRequestProperty("apikey", PUBLISHABLE_KEY)
            setRequestProperty("Authorization", "Bearer $accessToken")
            setRequestProperty("Accept", "application/json")
        }
        return try {
            val status = connection.responseCode
            val stream = if (status in 200..299) connection.inputStream else connection.errorStream
            val raw = stream?.bufferedReader()?.use { it.readText() }.orEmpty()
            val json = if (raw.isBlank()) JSONObject() else JSONObject(raw)
            if (status !in 200..299) throw IllegalStateException("Facebook অ্যাকাউন্টের তথ্য যাচাই করা যায়নি।")
            json
        } finally { connection.disconnect() }
    }

    suspend fun signInAnonymously(): AuthSession = withContext(Dispatchers.IO) {
        parseSession(request("/auth/v1/signup", JSONObject().put("data", JSONObject())))
    }

    suspend fun refreshSession(refreshToken: String): AuthSession = withContext(Dispatchers.IO) {
        parseSession(request("/auth/v1/token?grant_type=refresh_token", JSONObject().put("refresh_token", refreshToken)))
    }

    private fun parseSession(json: JSONObject): AuthSession {
        val access = json.optString("access_token")
        val refresh = json.optString("refresh_token")
        if (access.isBlank() || refresh.isBlank()) throw IllegalStateException("Supabase বৈধ সেশন ফেরত দেয়নি। আবার লগইন করো।")
        return AuthSession(access, refresh, json.optLong("expires_in", 3600L))
    }

    private fun request(path: String, body: JSONObject): JSONObject {
        val connection = (URL(BASE_URL + path).openConnection() as HttpURLConnection).apply {
            requestMethod = "POST"
            connectTimeout = 15000
            readTimeout = 15000
            doOutput = true
            setRequestProperty("apikey", PUBLISHABLE_KEY)
            setRequestProperty("Authorization", "Bearer $PUBLISHABLE_KEY")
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
                    .ifBlank { json.optString("error_description") }.ifBlank { "অনুরোধ ব্যর্থ হয়েছে (HTTP $status)।" }
                throw IllegalStateException(message)
            }
            json
        } finally { connection.disconnect() }
    }
}