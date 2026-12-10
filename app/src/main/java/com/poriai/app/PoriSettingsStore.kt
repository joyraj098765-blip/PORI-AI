package com.poriai.app

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

enum class PoriProvider(val label: String) {
    GEMINI("Gemini"), OPENAI_COMPATIBLE("OpenAI"), ANTHROPIC("Claude")
}

data class PoriSettings(
    val provider: PoriProvider = PoriProvider.GEMINI,
    val apiKey: String = "",
    val model: String = "gemini-4-carbon",
    val baseUrl: String = "https://generativelanguage.googleapis.com/v1beta"
)

class PoriSettingsStore(context: Context) {
    private val prefs = context.getSharedPreferences("pori_settings", Context.MODE_PRIVATE)

    fun load(providerOverride: PoriProvider? = null): PoriSettings {
        val selected = providerOverride ?: runCatching { PoriProvider.valueOf(prefs.getString("provider", PoriProvider.GEMINI.name)!!) }.getOrDefault(PoriProvider.GEMINI)
        val suffix = selected.name.lowercase()
        val legacyProvider = prefs.getString("provider", PoriProvider.GEMINI.name) == selected.name
        val encrypted = prefs.getString("api_key_$suffix", null) ?: if (legacyProvider) prefs.getString("api_key", null) else null
        val defaultModel = when (selected) {
            PoriProvider.GEMINI -> "gemini-4-carbon"
            PoriProvider.OPENAI_COMPATIBLE -> "gpt-6.2-astra"
            PoriProvider.ANTHROPIC -> "claude-opus-5-5"
        }
        val defaultBase = when (selected) {
            PoriProvider.GEMINI -> "https://generativelanguage.googleapis.com/v1beta"
            PoriProvider.OPENAI_COMPATIBLE -> "https://api.openai.com/v1"
            PoriProvider.ANTHROPIC -> "https://api.anthropic.com/v1"
        }
        val storedModel = prefs.getString("model_$suffix", null) ?: (if (legacyProvider) prefs.getString("model", null) else null)
        val storedBase = prefs.getString("base_url_$suffix", null) ?: (if (legacyProvider) prefs.getString("base_url", null) else null)
        return PoriSettings(
            provider = selected,
            apiKey = runCatching { decrypt(encrypted).trim() }.getOrDefault(""),
            model = storedModel ?: defaultModel,
            baseUrl = storedBase ?: defaultBase
        )
    }

    fun loadConfigured(): List<PoriSettings> = PoriProvider.entries.map { load(it) }.filter { it.apiKey.isNotBlank() && it.model.isNotBlank() }

    fun save(settings: PoriSettings) {
        val encryptedKey = if (settings.apiKey.isBlank()) null else encrypt(settings.apiKey.trim())
        val suffix = settings.provider.name.lowercase()
        val editor = prefs.edit()
        // Preserve a legacy Gemini profile before replacing the old shared settings.
        if (prefs.getString("api_key_gemini", null) == null &&
            prefs.getString("provider", PoriProvider.GEMINI.name) == PoriProvider.GEMINI.name) {
            editor.putString("api_key_gemini", prefs.getString("api_key", null))
                .putString("model_gemini", prefs.getString("model", null))
                .putString("base_url_gemini", prefs.getString("base_url", null))
        }
        editor.putString("provider", settings.provider.name)
            .putString("api_key_$suffix", encryptedKey)
            .putString("model_$suffix", settings.model.trim())
            .putString("base_url_$suffix", settings.baseUrl.trim().trimEnd('/'))
            .putString("api_key", encryptedKey)
            .putString("model", settings.model.trim())
            .putString("base_url", settings.baseUrl.trim().trimEnd('/'))
            .apply()
    }
    private fun encrypt(value: String): String {
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, getOrCreateKey())
        val encrypted = cipher.doFinal(value.toByteArray(Charsets.UTF_8))
        return Base64.encodeToString(cipher.iv, Base64.NO_WRAP) + ":" + Base64.encodeToString(encrypted, Base64.NO_WRAP)
    }

    private fun decrypt(value: String?): String {
        if (value.isNullOrBlank()) return ""
        val parts = value.split(":", limit = 2)
        require(parts.size == 2) { "Invalid encrypted API key" }
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.DECRYPT_MODE, getOrCreateKey(), GCMParameterSpec(128, Base64.decode(parts[0], Base64.NO_WRAP)))
        return String(cipher.doFinal(Base64.decode(parts[1], Base64.NO_WRAP)), Charsets.UTF_8)
    }

    private fun getOrCreateKey(): SecretKey {
        val keyStore = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        (keyStore.getKey(KEY_ALIAS, null) as? SecretKey)?.let { return it }
        val generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore")
        generator.init(KeyGenParameterSpec.Builder(KEY_ALIAS, KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM).setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
            .setRandomizedEncryptionRequired(true).build())
        return generator.generateKey()
    }

    private companion object { const val KEY_ALIAS = "pori_api_key_v1" }
}
