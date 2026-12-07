package com.app.sirajmessenger.core.security

import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import com.app.sirajmessenger.data.local.VaultCrypto
import java.security.KeyStore
import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.SecretKeySpec

/**
 * Pure Kotlin RFC-4648 Base64 codec compatible with Android API 24+ and JVM 17 unit tests.
 */
object SirajBase64 {
    private const val ALPHABET = "ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789+/"
    private val REVERSE = IntArray(128) { -1 }.apply {
        ALPHABET.forEachIndexed { i, c -> this[c.code] = i }
    }

    fun encode(data: ByteArray): String {
        if (data.isEmpty()) return ""
        val out = StringBuilder(((data.size + 2) / 3) * 4)
        var i = 0
        while (i < data.size) {
            val b0 = data[i++].toInt() and 0xFF
            val hasB1 = i < data.size
            val b1 = if (hasB1) data[i++].toInt() and 0xFF else 0
            val hasB2 = i < data.size
            val b2 = if (hasB2) data[i++].toInt() and 0xFF else 0

            val triple = (b0 shl 16) or (b1 shl 8) or b2
            out.append(ALPHABET[(triple shr 18) and 0x3F])
            out.append(ALPHABET[(triple shr 12) and 0x3F])
            out.append(if (hasB1) ALPHABET[(triple shr 6) and 0x3F] else '=')
            out.append(if (hasB2) ALPHABET[triple and 0x3F] else '=')
        }
        return out.toString()
    }

    fun decode(input: String): ByteArray {
        val clean = input.filter { !it.isWhitespace() }
        if (clean.isEmpty()) return ByteArray(0)
        require(clean.length % 4 == 0) { "Invalid Base64 length" }
        val padding = when {
            clean.endsWith("==") -> 2
            clean.endsWith("=") -> 1
            else -> 0
        }
        val out = ByteArray((clean.length / 4) * 3 - padding)
        var outIdx = 0
        var i = 0
        while (i < clean.length) {
            val c0 = decodeChar(clean[i++])
            val c1 = decodeChar(clean[i++])
            val c2 = if (clean[i] == '=') { i++; 0 } else decodeChar(clean[i++])
            val c3 = if (clean[i] == '=') { i++; 0 } else decodeChar(clean[i++])
            val triple = (c0 shl 18) or (c1 shl 12) or (c2 shl 6) or c3
            if (outIdx < out.size) out[outIdx++] = ((triple shr 16) and 0xFF).toByte()
            if (outIdx < out.size) out[outIdx++] = ((triple shr 8) and 0xFF).toByte()
            if (outIdx < out.size) out[outIdx++] = (triple and 0xFF).toByte()
        }
        return out
    }

    private fun decodeChar(ch: Char): Int {
        val code = ch.code
        require(code in 0..127 && REVERSE[code] >= 0) { "Invalid Base64 character: $ch" }
        return REVERSE[code]
    }
}

/**
 * Standard JCA AES-256-GCM authenticated encryption with PBKDF2-HMAC-SHA256 key derivation.
 * Uses NIST SP 800-38D 96-bit random IV and 128-bit GCM authentication tag.
 */
object SirajAesGcmCrypto {
    private val random = SecureRandom()
    private const val CIPHER_TRANSFORMATION = "AES/GCM/NoPadding"
    private const val IV_BYTES = 12
    private const val SALT_BYTES = 16
    private const val GCM_TAG_BITS = 128

    data class EncryptedPayload(
        val saltBase64: String,
        val ivBase64: String,
        val ciphertextBase64: String,
        val iterations: Int,
    )

    fun encryptWithPassphrase(
        plaintextUtf8: String,
        passphrase: String,
        iterations: Int = VaultCrypto.PBKDF2_ITERATIONS,
    ): EncryptedPayload {
        require(passphrase.length >= 6) { "Passphrase must be at least 6 characters" }
        val salt = ByteArray(SALT_BYTES).also { random.nextBytes(it) }
        val iv = ByteArray(IV_BYTES).also { random.nextBytes(it) }
        val keyBytes = VaultCrypto.derivePbkdf2(passphrase.toCharArray(), salt, iterations)
        val secretKey = SecretKeySpec(keyBytes, "AES")
        return try {
            val cipher = Cipher.getInstance(CIPHER_TRANSFORMATION)
            cipher.init(Cipher.ENCRYPT_MODE, secretKey, GCMParameterSpec(GCM_TAG_BITS, iv))
            val encrypted = cipher.doFinal(plaintextUtf8.toByteArray(Charsets.UTF_8))
            EncryptedPayload(
                saltBase64 = SirajBase64.encode(salt),
                ivBase64 = SirajBase64.encode(iv),
                ciphertextBase64 = SirajBase64.encode(encrypted),
                iterations = iterations,
            )
        } finally {
            keyBytes.fill(0)
        }
    }

    fun decryptWithPassphrase(payload: EncryptedPayload, passphrase: String): String {
        val salt = SirajBase64.decode(payload.saltBase64)
        val iv = SirajBase64.decode(payload.ivBase64)
        val ciphertext = SirajBase64.decode(payload.ciphertextBase64)
        val keyBytes = VaultCrypto.derivePbkdf2(passphrase.toCharArray(), salt, payload.iterations)
        val secretKey = SecretKeySpec(keyBytes, "AES")
        return try {
            val cipher = Cipher.getInstance(CIPHER_TRANSFORMATION)
            cipher.init(Cipher.DECRYPT_MODE, secretKey, GCMParameterSpec(GCM_TAG_BITS, iv))
            String(cipher.doFinal(ciphertext), Charsets.UTF_8)
        } finally {
            keyBytes.fill(0)
        }
    }
}

/**
 * Hardware-backed Android Keystore AES-256-GCM cipher for protecting sensitive local session tokens.
 */
object AndroidKeystoreVault {
    private const val ANDROID_KEYSTORE = "AndroidKeyStore"
    private const val KEY_ALIAS = "siraj_master_token_key_v5"
    private const val TRANSFORMATION = "AES/GCM/NoPadding"
    private const val GCM_TAG_BITS = 128

    private fun getOrCreateMasterKey(): SecretKey {
        val ks = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
        val existing = ks.getEntry(KEY_ALIAS, null) as? KeyStore.SecretKeyEntry
        if (existing != null) return existing.secretKey

        val keyGenerator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, ANDROID_KEYSTORE)
        val spec = KeyGenParameterSpec.Builder(
            KEY_ALIAS,
            KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT,
        )
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
            .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
            .setKeySize(256)
            .setRandomizedEncryptionRequired(true)
            .build()
        keyGenerator.init(spec)
        return keyGenerator.generateKey()
    }

    fun encryptSecret(plaintext: String): String {
        if (plaintext.isEmpty()) return ""
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.ENCRYPT_MODE, getOrCreateMasterKey())
        val iv = cipher.iv
        val ciphertext = cipher.doFinal(plaintext.toByteArray(Charsets.UTF_8))
        return "ks5:${SirajBase64.encode(iv)}:${SirajBase64.encode(ciphertext)}"
    }

    fun decryptSecret(encoded: String?): String? {
        if (encoded.isNullOrBlank()) return null
        if (!encoded.startsWith("ks5:")) return null
        val parts = encoded.split(':')
        if (parts.size != 3) return null
        return runCatching {
            val iv = SirajBase64.decode(parts[1])
            val ciphertext = SirajBase64.decode(parts[2])
            val cipher = Cipher.getInstance(TRANSFORMATION)
            cipher.init(Cipher.DECRYPT_MODE, getOrCreateMasterKey(), GCMParameterSpec(GCM_TAG_BITS, iv))
            String(cipher.doFinal(ciphertext), Charsets.UTF_8)
        }.getOrNull()
    }
}
