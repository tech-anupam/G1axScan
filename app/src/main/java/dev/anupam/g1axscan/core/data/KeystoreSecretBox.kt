package dev.anupam.g1axscan.core.data

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

class KeystoreSecretBox(context: Context) {
    private val prefs = context.getSharedPreferences("g1axscan_secrets", Context.MODE_PRIVATE)
    private val alias = "g1axscan_ai_master_key"

    fun hasKey(provider: AiProvider): Boolean {
        return !prefs.getString(slot(provider), null).isNullOrEmpty()
    }

    fun saveKey(provider: AiProvider, rawKey: String) {
        val clean = rawKey.trim()
        if (clean.isEmpty()) {
            clearKey(provider)
            return
        }
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, getOrCreateSecretKey())
        val iv = cipher.iv
        val encrypted = cipher.doFinal(clean.toByteArray(Charsets.UTF_8))
        val encoded = Base64.encodeToString(iv, Base64.NO_WRAP) + ":" +
            Base64.encodeToString(encrypted, Base64.NO_WRAP)
        prefs.edit().putString(slot(provider), encoded).apply()
    }

    fun readKey(provider: AiProvider): String? {
        val stored = prefs.getString(slot(provider), null) ?: return null
        val parts = stored.split(":")
        if (parts.size != 2) return null
        return runCatching {
            val iv = Base64.decode(parts[0], Base64.NO_WRAP)
            val data = Base64.decode(parts[1], Base64.NO_WRAP)
            val cipher = Cipher.getInstance("AES/GCM/NoPadding")
            cipher.init(Cipher.DECRYPT_MODE, getOrCreateSecretKey(), GCMParameterSpec(128, iv))
            String(cipher.doFinal(data), Charsets.UTF_8)
        }.getOrNull()
    }

    fun clearKey(provider: AiProvider) {
        prefs.edit().remove(slot(provider)).apply()
    }

    fun maskedKey(provider: AiProvider): String {
        val raw = readKey(provider) ?: return "Not set"
        if (raw.length <= 8) return "********"
        return raw.take(4) + "...." + raw.takeLast(4)
    }

    private fun slot(provider: AiProvider): String = "enc_${provider.name.lowercase()}"

    private fun getOrCreateSecretKey(): SecretKey {
        val keyStore = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        val existing = keyStore.getKey(alias, null) as? SecretKey
        if (existing != null) return existing
        val generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore")
        val spec = KeyGenParameterSpec.Builder(
            alias,
            KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
        )
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
            .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
            .setKeySize(256)
            .build()
        generator.init(spec)
        return generator.generateKey()
    }
}
