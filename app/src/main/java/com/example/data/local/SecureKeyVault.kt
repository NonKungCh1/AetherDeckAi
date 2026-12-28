package com.example.data.local

import android.content.Context
import android.content.SharedPreferences
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/**
 * On-device Android Keystore AES-256-GCM vault for API keys, MCP auth tokens,
 * and remote Linux bearer tokens. Secrets stored here are NEVER synced to Firestore
 * and NEVER logged.
 */
class SecureKeyVault(context: Context) {
    private val prefs: SharedPreferences = context.applicationContext
        .getSharedPreferences("omniai_secure_vault", Context.MODE_PRIVATE)

    private val _configuredKeys = MutableStateFlow<Set<String>>(loadConfiguredKeys())
    val configuredKeys: StateFlow<Set<String>> = _configuredKeys.asStateFlow()

    private fun getOrCreateKey(): SecretKey {
        val keyStore = KeyStore.getInstance(KEYSTORE_PROVIDER).apply { load(null) }
        val existing = keyStore.getKey(KEY_ALIAS, null) as? SecretKey
        if (existing != null) return existing

        val generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, KEYSTORE_PROVIDER)
        val spec = KeyGenParameterSpec.Builder(
            KEY_ALIAS,
            KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
        )
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
            .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
            .setKeySize(256)
            .build()
        generator.init(spec)
        return generator.generateKey()
    }

    private fun encrypt(plainText: String): String {
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.ENCRYPT_MODE, getOrCreateKey())
        val iv = cipher.iv
        val cipherBytes = cipher.doFinal(plainText.toByteArray(Charsets.UTF_8))
        val combined = ByteArray(1 + iv.size + cipherBytes.size)
        combined[0] = iv.size.toByte()
        System.arraycopy(iv, 0, combined, 1, iv.size)
        System.arraycopy(cipherBytes, 0, combined, 1 + iv.size, cipherBytes.size)
        return Base64.encodeToString(combined, Base64.NO_WRAP)
    }

    private fun decrypt(encoded: String): String? {
        return try {
            val combined = Base64.decode(encoded, Base64.NO_WRAP)
            val ivLen = combined[0].toInt()
            val iv = combined.copyOfRange(1, 1 + ivLen)
            val cipherBytes = combined.copyOfRange(1 + ivLen, combined.size)
            val cipher = Cipher.getInstance(TRANSFORMATION)
            cipher.init(Cipher.DECRYPT_MODE, getOrCreateKey(), GCMParameterSpec(128, iv))
            String(cipher.doFinal(cipherBytes), Charsets.UTF_8)
        } catch (_: Exception) {
            null
        }
    }

    private fun loadConfiguredKeys(): Set<String> = runCatching {
        prefs.all.keys.toSet()
    }.getOrDefault(emptySet())

    fun setSecret(slot: String, value: String) {
        val trimmed = value.trim().trim('"', '\'')
        runCatching {
            if (trimmed.isEmpty()) {
                prefs.edit().remove(slot).apply()
            } else {
                prefs.edit().putString(slot, encrypt(trimmed)).apply()
            }
        }
        _configuredKeys.value = loadConfiguredKeys()
    }

    fun getSecret(slot: String): String? {
        val encoded = runCatching { prefs.getString(slot, null) }.getOrNull() ?: return null
        return decrypt(encoded)
    }

    fun hasSecret(slot: String): Boolean = !getSecret(slot).isNullOrBlank()

    fun removeSecret(slot: String) {
        runCatching { prefs.edit().remove(slot).apply() }
        _configuredKeys.value = loadConfiguredKeys()
    }

    fun allSecrets(): Map<String, String> = runCatching {
        prefs.all.keys.mapNotNull { slot ->
            getSecret(slot)?.takeIf { it.isNotBlank() }?.let { slot to it }
        }.toMap()
    }.getOrDefault(emptyMap())

    companion object {
        private const val KEYSTORE_PROVIDER = "AndroidKeyStore"
        private const val KEY_ALIAS = "omniai_vault_aes256_gcm"
        private const val TRANSFORMATION = "AES/GCM/NoPadding"

        fun providerSlot(providerId: String) = "provider_key_$providerId"
        fun mcpSlot(serverId: String) = "mcp_token_$serverId"
        const val REMOTE_LINUX_TOKEN = "remote_linux_bearer_token"
        const val DESKTOP_BRIDGE_TOKEN = "desktop_bridge_pairing_token"
    }
}
