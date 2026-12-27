package com.example.data.sync

import android.util.Base64
import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec

data class EncryptedPayload(
    val cipherText: String,
    val iv: String,
    val version: Int = 1
)

/**
 * Client-side AES-256-GCM encryption for syncing user API keys and MCP/Linux tokens
 * inside the user's strictly owner-scoped Firestore vault (`users/{uid}/encryptedVault`).
 * Plaintext secrets are never stored in Firestore or logged.
 */
object CloudVaultCrypto {
    private const val TRANSFORMATION = "AES/GCM/NoPadding"
    private const val KEY_LENGTH_BITS = 256
    private const val ITERATIONS = 10_000
    private const val IV_LENGTH_BYTES = 12
    private const val TAG_LENGTH_BITS = 128

    private fun deriveKey(userId: String): SecretKeySpec {
        val salt = "aetherdeckai_cloud_vault_v1:$userId".toByteArray(Charsets.UTF_8)
        val spec = PBEKeySpec(userId.toCharArray(), salt, ITERATIONS, KEY_LENGTH_BITS)
        val factory = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256")
        val keyBytes = factory.generateSecret(spec).encoded
        return SecretKeySpec(keyBytes, "AES")
    }

    fun encrypt(userId: String, plainText: String): EncryptedPayload? {
        if (userId.isBlank() || plainText.isBlank()) return null
        return runCatching {
            val iv = ByteArray(IV_LENGTH_BYTES).also { SecureRandom().nextBytes(it) }
            val cipher = Cipher.getInstance(TRANSFORMATION)
            cipher.init(Cipher.ENCRYPT_MODE, deriveKey(userId), GCMParameterSpec(TAG_LENGTH_BITS, iv))
            val encrypted = cipher.doFinal(plainText.toByteArray(Charsets.UTF_8))
            EncryptedPayload(
                cipherText = Base64.encodeToString(encrypted, Base64.NO_WRAP),
                iv = Base64.encodeToString(iv, Base64.NO_WRAP),
                version = 1
            )
        }.getOrNull()
    }

    fun decrypt(userId: String, cipherText: String, ivBase64: String): String? {
        if (userId.isBlank() || cipherText.isBlank() || ivBase64.isBlank()) return null
        return runCatching {
            val iv = Base64.decode(ivBase64, Base64.NO_WRAP)
            val encrypted = Base64.decode(cipherText, Base64.NO_WRAP)
            val cipher = Cipher.getInstance(TRANSFORMATION)
            cipher.init(Cipher.DECRYPT_MODE, deriveKey(userId), GCMParameterSpec(TAG_LENGTH_BITS, iv))
            String(cipher.doFinal(encrypted), Charsets.UTF_8)
        }.getOrNull()
    }
}
