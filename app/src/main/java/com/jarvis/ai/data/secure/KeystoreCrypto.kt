package com.jarvis.ai.data.secure

import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import java.io.File
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/**
 * Encrypts local files with an AES-256-GCM key that lives in the Android Keystore.
 *
 * The key never leaves the phone's secure hardware. Without this phone, the
 * encrypted files (chat, tasks, memory, proxy token) cannot be read.
 */
object KeystoreCrypto {
    private const val ALIAS = "jarvis_store_key_v1"
    private const val IV_SIZE = 12
    private const val TAG_BITS = 128

    private fun getOrCreateKey(): SecretKey {
        val keyStore = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        val existing = keyStore.getEntry(ALIAS, null) as? KeyStore.SecretKeyEntry
        if (existing != null) return existing.secretKey

        val generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore")
        val spec = KeyGenParameterSpec.Builder(
            ALIAS,
            KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT,
        )
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
            .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
            .setKeySize(256)
            .build()
        generator.init(spec)
        return generator.generateKey()
    }

    fun encrypt(plain: ByteArray): ByteArray {
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, getOrCreateKey())
        val iv = cipher.iv
        val body = cipher.doFinal(plain)
        return byteArrayOf(iv.size.toByte()) + iv + body
    }

    /** Returns null when the data cannot be decrypted (for example after a key reset). */
    fun decrypt(data: ByteArray): ByteArray? {
        return try {
            val ivSize = data[0].toInt()
            val iv = data.copyOfRange(1, 1 + ivSize)
            val body = data.copyOfRange(1 + ivSize, data.size)
            val cipher = Cipher.getInstance("AES/GCM/NoPadding")
            cipher.init(Cipher.DECRYPT_MODE, getOrCreateKey(), GCMParameterSpec(TAG_BITS, iv))
            cipher.doFinal(body)
        } catch (_: Exception) {
            null
        }
    }

    fun writeFile(file: File, text: String) {
        file.parentFile?.mkdirs()
        file.writeBytes(encrypt(text.toByteArray(Charsets.UTF_8)))
    }

    fun readFile(file: File): String? {
        if (!file.exists()) return null
        return try {
            decrypt(file.readBytes())?.toString(Charsets.UTF_8)
        } catch (_: Exception) {
            null
        }
    }

    /** Deletes the hardware key. Old encrypted files become unreadable forever. */
    fun resetKey() {
        try {
            val keyStore = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
            keyStore.deleteEntry(ALIAS)
        } catch (_: Exception) {
            // Nothing to delete.
        }
    }
}
