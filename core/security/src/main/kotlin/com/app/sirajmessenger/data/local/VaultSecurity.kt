package com.app.sirajmessenger.data.local

import java.security.MessageDigest
import java.security.SecureRandom
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.PBEKeySpec

/**
 * Hardened Vault PIN Key Derivation (PBKDF2-HMAC-SHA256, 120,000 iterations)
 * with backward-compatible verification of legacy v4$ single-round SHA-256 hashes.
 */
object VaultCrypto {
    private val random = SecureRandom()
    const val PBKDF2_ITERATIONS = 120_000
    private const val DERIVED_KEY_BITS = 256

    fun isValidPin(pin: String): Boolean = Regex("^\\d{4,8}$").matches(pin)

    fun hashPin(pin: String, saltHex: String? = null, iterations: Int = PBKDF2_ITERATIONS): String {
        val salt = saltHex?.fromHex() ?: ByteArray(16).also { random.nextBytes(it) }
        val derived = derivePbkdf2(pin.toCharArray(), salt, iterations)
        return "v5\$$iterations\$${salt.toHex()}\$${derived.toHex()}"
    }

    fun needsUpgrade(storedRecord: String?): Boolean {
        if (storedRecord.isNullOrBlank()) return false
        return storedRecord.startsWith("v4$")
    }

    fun verifyPin(pin: String, storedRecord: String?): Boolean {
        if (storedRecord.isNullOrBlank()) return false
        val parts = storedRecord.split('$')
        return when {
            parts.size == 4 && parts[0] == "v5" -> {
                val iter = parts[1].toIntOrNull()?.takeIf { it in 10_000..1_000_000 } ?: return false
                val expected = hashPin(pin, saltHex = parts[2], iterations = iter)
                constantTimeEquals(expected, storedRecord)
            }
            parts.size == 3 && parts[0] == "v4" -> {
                val legacyDigest = MessageDigest.getInstance("SHA-256")
                    .digest("${parts[1]}:$pin:siraj-vault-v4".toByteArray(Charsets.UTF_8))
                    .toHex()
                constantTimeEquals("v4\$${parts[1]}\$$legacyDigest", storedRecord)
            }
            else -> false
        }
    }

    internal fun derivePbkdf2(password: CharArray, salt: ByteArray, iterations: Int = PBKDF2_ITERATIONS): ByteArray {
        val spec = PBEKeySpec(password, salt, iterations, DERIVED_KEY_BITS)
        return try {
            SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).encoded
        } finally {
            spec.clearPassword()
        }
    }

    private fun constantTimeEquals(a: String, b: String): Boolean {
        if (a.length != b.length) return false
        var diff = 0
        for (i in a.indices) {
            diff = diff or (a[i].code xor b[i].code)
        }
        return diff == 0
    }

    internal fun ByteArray.toHex(): String = joinToString("") { "%02x".format(it) }

    internal fun String.fromHex(): ByteArray {
        require(length % 2 == 0) { "Invalid hex string length" }
        return ByteArray(length / 2) { i ->
            substring(i * 2, i * 2 + 2).toInt(16).toByte()
        }
    }
}

/**
 * Vault brute-force lockout tracker supporting persistent snapshots across app restarts.
 */
class VaultPinLockout(
    private val maxAttempts: Int = 5,
    private val baseLockDurationMs: Long = 30_000L,
    initialFailedAttempts: Int = 0,
    initialLockedUntilMs: Long = 0L,
) {
    private var failedAttempts = initialFailedAttempts.coerceAtLeast(0)
    private var lockedUntilMs = initialLockedUntilMs.coerceAtLeast(0L)

    data class Snapshot(
        val failedAttempts: Int,
        val lockedUntilMs: Long,
    )

    data class Status(
        val locked: Boolean,
        val remainingSeconds: Long,
        val attemptsLeft: Int,
    )

    fun snapshot(): Snapshot = Snapshot(failedAttempts = failedAttempts, lockedUntilMs = lockedUntilMs)

    fun restore(snapshot: Snapshot) {
        failedAttempts = snapshot.failedAttempts.coerceAtLeast(0)
        lockedUntilMs = snapshot.lockedUntilMs.coerceAtLeast(0L)
    }

    fun getStatus(nowMs: Long = System.currentTimeMillis()): Status {
        if (nowMs < lockedUntilMs) {
            val secs = ((lockedUntilMs - nowMs) + 999L) / 1000L
            return Status(locked = true, remainingSeconds = secs.coerceAtLeast(1L), attemptsLeft = 0)
        }
        if (lockedUntilMs != 0L && nowMs >= lockedUntilMs) {
            failedAttempts = 0
            lockedUntilMs = 0L
        }
        return Status(
            locked = false,
            remainingSeconds = 0L,
            attemptsLeft = (maxAttempts - failedAttempts).coerceAtLeast(0),
        )
    }

    fun recordSuccess(): Snapshot {
        failedAttempts = 0
        lockedUntilMs = 0L
        return snapshot()
    }

    fun recordFailure(nowMs: Long = System.currentTimeMillis()): Status {
        failedAttempts += 1
        if (failedAttempts >= maxAttempts) {
            lockedUntilMs = nowMs + baseLockDurationMs
        }
        return getStatus(nowMs)
    }
}
