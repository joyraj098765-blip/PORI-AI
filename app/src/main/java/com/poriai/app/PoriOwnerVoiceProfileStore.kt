package com.poriai.app

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.DataInputStream
import java.io.DataOutputStream
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/**
 * Encrypted, on-device storage for a speaker-embedding profile.
 *
 * This class deliberately stores embeddings, not microphone recordings. It does not
 * create embeddings or authenticate a speaker; a vetted on-device speaker model and
 * a fail-closed verification gate must be integrated before this profile is trusted.
 */
internal class PoriOwnerVoiceProfileStore(context: Context) {
    private val prefs = context.applicationContext
        .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    data class Profile(
        val modelId: String,
        val embedding: FloatArray,
        val sampleCount: Int,
        val enrolledAtEpochMs: Long
    )

    fun save(profile: Profile) {
        require(profile.modelId.isNotBlank()) { "Model ID is required." }
        require(profile.modelId.length <= MAX_MODEL_ID_LENGTH) { "Model ID is too long." }
        require(profile.embedding.size in MIN_EMBEDDING_SIZE..MAX_EMBEDDING_SIZE) {
            "Invalid speaker embedding size."
        }
        require(profile.embedding.all { it.isFinite() }) { "Embedding contains invalid values." }
        require(profile.sampleCount in 1..MAX_SAMPLE_COUNT) { "Invalid enrollment sample count." }
        require(profile.enrolledAtEpochMs > 0L) { "Invalid enrollment timestamp." }

        val plain = ByteArrayOutputStream().use { bytes ->
            DataOutputStream(bytes).use { output ->
                output.writeInt(FORMAT_MAGIC)
                output.writeInt(FORMAT_VERSION)
                output.writeLong(profile.enrolledAtEpochMs)
                output.writeInt(profile.sampleCount)
                output.writeUTF(profile.modelId)
                output.writeInt(profile.embedding.size)
                profile.embedding.forEach(output::writeFloat)
            }
            bytes.toByteArray()
        }
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.ENCRYPT_MODE, getOrCreateKey())
        cipher.updateAAD(AAD)
        val encrypted = cipher.doFinal(plain)
        val value = Base64.encodeToString(cipher.iv, Base64.NO_WRAP) + ":" +
            Base64.encodeToString(encrypted, Base64.NO_WRAP)
        check(prefs.edit().putString(KEY_PROFILE, value).commit()) {
            "Could not save the encrypted owner voice profile."
        }
    }

    fun load(): Profile? {
        val stored = prefs.getString(KEY_PROFILE, null) ?: return null
        return runCatching {
            val parts = stored.split(":", limit = 2)
            require(parts.size == 2) { "Invalid encrypted profile." }
            val iv = Base64.decode(parts[0], Base64.NO_WRAP)
            val encrypted = Base64.decode(parts[1], Base64.NO_WRAP)
            require(iv.size == GCM_IV_LENGTH_BYTES) { "Invalid profile IV." }

            val cipher = Cipher.getInstance(TRANSFORMATION)
            cipher.init(Cipher.DECRYPT_MODE, getOrCreateKey(), GCMParameterSpec(GCM_TAG_LENGTH_BITS, iv))
            cipher.updateAAD(AAD)
            val plain = cipher.doFinal(encrypted)
            DataInputStream(ByteArrayInputStream(plain)).use { input ->
                require(input.readInt() == FORMAT_MAGIC) { "Unknown profile format." }
                require(input.readInt() == FORMAT_VERSION) { "Unsupported profile version." }
                val enrolledAt = input.readLong()
                val sampleCount = input.readInt()
                val modelId = input.readUTF()
                val size = input.readInt()
                require(enrolledAt > 0L) { "Invalid enrollment timestamp." }
                require(sampleCount in 1..MAX_SAMPLE_COUNT) { "Invalid sample count." }
                require(modelId.isNotBlank() && modelId.length <= MAX_MODEL_ID_LENGTH) {
                    "Invalid model ID."
                }
                require(size in MIN_EMBEDDING_SIZE..MAX_EMBEDDING_SIZE) {
                    "Invalid embedding size."
                }
                val embedding = FloatArray(size) { input.readFloat() }
                require(embedding.all { it.isFinite() }) { "Invalid embedding values." }
                require(input.available() == 0) { "Unexpected profile data." }
                Profile(modelId, embedding, sampleCount, enrolledAt)
            }
        }.getOrNull()
    }

    fun isEnrolled(): Boolean = prefs.contains(KEY_PROFILE)

    fun clear() {
        // Remove the encrypted payload first, then destroy the wrapping key so a
        // copied preference value cannot be decrypted after the owner opts out.
        check(prefs.edit().remove(KEY_PROFILE).commit()) {
            "Could not remove the owner voice profile."
        }
        val keyStore = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
        if (keyStore.containsAlias(KEY_ALIAS)) {
            keyStore.deleteEntry(KEY_ALIAS)
            check(!keyStore.containsAlias(KEY_ALIAS)) {
                "Could not destroy the owner voice encryption key."
            }
        }
    }

    private fun getOrCreateKey(): SecretKey {
        val keyStore = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
        (keyStore.getKey(KEY_ALIAS, null) as? SecretKey)?.let { return it }

        val generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, ANDROID_KEYSTORE)
        generator.init(
            KeyGenParameterSpec.Builder(
                KEY_ALIAS,
                KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
            )
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setRandomizedEncryptionRequired(true)
                .build()
        )
        return generator.generateKey()
    }

    private companion object {
        const val PREFS_NAME = "pori_owner_voice_profile"
        const val KEY_PROFILE = "encrypted_embedding_profile"
        const val KEY_ALIAS = "pori_owner_voice_profile_v1"
        const val ANDROID_KEYSTORE = "AndroidKeyStore"
        const val TRANSFORMATION = "AES/GCM/NoPadding"
        const val FORMAT_MAGIC = 0x504F5256 // PORV
        const val FORMAT_VERSION = 1
        const val GCM_IV_LENGTH_BYTES = 12
        const val GCM_TAG_LENGTH_BITS = 128
        const val MAX_MODEL_ID_LENGTH = 128
        const val MIN_EMBEDDING_SIZE = 64
        const val MAX_EMBEDDING_SIZE = 4096
        const val MAX_SAMPLE_COUNT = 100
        val AAD = "PORI_OWNER_VOICE_PROFILE_V1".toByteArray(Charsets.UTF_8)
    }
}
