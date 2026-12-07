package com.app.sirajmessenger.core.security

import com.app.sirajmessenger.data.local.BackupParseResult
import com.app.sirajmessenger.data.local.LocalBackupEngine
import com.app.sirajmessenger.data.local.VaultCrypto
import com.app.sirajmessenger.data.local.VaultPinLockout
import com.app.sirajmessenger.data.model.ChatMessage
import com.app.sirajmessenger.data.model.ChatThread
import com.app.sirajmessenger.data.model.SirajState
import com.app.sirajmessenger.data.model.UserProfile
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.security.MessageDigest

class SirajSecurityUnitTest {

    @Test
    fun base64CodecHandlesEmptyUtf8AndBinaryRoundTrips() {
        assertEquals("", SirajBase64.encode(ByteArray(0)))
        assertArrayEquals(ByteArray(0), SirajBase64.decode(""))

        val samples = listOf(
            "Siraj v5",
            "سراج · الخصوصية أولاً",
            "a",
            "ab",
            "abc",
            "abcd",
        )
        for (sample in samples) {
            val bytes = sample.toByteArray(Charsets.UTF_8)
            val encoded = SirajBase64.encode(bytes)
            assertArrayEquals(bytes, SirajBase64.decode(encoded))
        }
    }

    @Test
    fun vaultPinUsesPbkdf2AndVerifiesLegacyV4Hashes() {
        val hash1 = VaultCrypto.hashPin("2580")
        val hash2 = VaultCrypto.hashPin("2580")
        assertTrue(hash1.startsWith("v5$120000$"))
        assertFalse(hash1 == hash2)
        assertFalse(VaultCrypto.needsUpgrade(hash1))
        assertTrue(VaultCrypto.verifyPin("2580", hash1))
        assertFalse(VaultCrypto.verifyPin("0000", hash1))

        // Legacy v4 SHA-256 record should still verify and flag needsUpgrade = true
        val salt = "00112233445566778899aabbccddeeff"
        val legacyDigest = MessageDigest.getInstance("SHA-256")
            .digest("$salt:1357:siraj-vault-v4".toByteArray(Charsets.UTF_8))
            .joinToString("") { "%02x".format(it) }
        val legacyRecord = "v4\$$salt\$$legacyDigest"
        assertTrue(VaultCrypto.needsUpgrade(legacyRecord))
        assertTrue(VaultCrypto.verifyPin("1357", legacyRecord))
        assertFalse(VaultCrypto.verifyPin("9999", legacyRecord))
    }

    @Test
    fun vaultLockoutPersistsAcrossSimulatedProcessRestart() {
        val t0 = 5_000_000L
        val lockout1 = VaultPinLockout(maxAttempts = 3, baseLockDurationMs = 30_000L)
        lockout1.recordFailure(t0)
        lockout1.recordFailure(t0)
        val lockedStatus = lockout1.recordFailure(t0)
        assertTrue(lockedStatus.locked)

        // Simulate app kill + restore from DataStore snapshot
        val saved = lockout1.snapshot()
        val lockout2 = VaultPinLockout(maxAttempts = 3, baseLockDurationMs = 30_000L)
        lockout2.restore(saved)
        val afterRestart = lockout2.getStatus(t0 + 10_000L)
        assertTrue(afterRestart.locked)
        assertEquals(20L, afterRestart.remainingSeconds)
        assertFalse(lockout2.getStatus(t0 + 31_000L).locked)

        // Second lockout must double exponentially (30s -> 60s)
        val t1 = t0 + 35_000L
        lockout2.recordFailure(t1)
        lockout2.recordFailure(t1)
        val secondLock = lockout2.recordFailure(t1)
        assertTrue(secondLock.locked)
        assertEquals(60L, secondLock.remainingSeconds)

        // Simulated reboot (elapsedRealtime resets near 0) clamps persisted lockedUntilMs
        val afterReboot = lockout2.getStatus(nowMs = 1_000L)
        assertTrue(afterReboot.locked)
        assertEquals(30L, afterReboot.remainingSeconds)

        // Successful unlock resets exponential counter
        lockout2.recordSuccess()
        assertEquals(0, lockout2.snapshot().lockoutCount)
    }

    @Test
    fun encryptedBackupRoundTripsAndRejectsWrongPasswordOrTamper() {
        val state = SirajState(
            profile = UserProfile(name = "موري", sirajId = "mori", email = "mori@siraj.ly", onboarded = true),
            chats = listOf(
                ChatThread(
                    id = "c-1",
                    name = "ملاحظاتي",
                    handle = "@notes",
                    lastMessage = "رسالة سرية مشفرة",
                    messages = listOf(
                        ChatMessage(id = "m-1", fromMe = true, text = "رسالة سرية مشفرة", createdAtLabel = "22:15"),
                    ),
                ),
            ),
        )

        val encrypted = LocalBackupEngine.exportEncryptedJson(state, passphrase = "siraj-secret-pass", exportedAtMs = 1700000000000L)
        assertFalse(encrypted.contains("رسالة سرية مشفرة")) // Never plaintext!

        // Without passphrase -> NeedsPassphrase
        val promptResult = LocalBackupEngine.importJson(encrypted)
        assertTrue(promptResult is BackupParseResult.NeedsPassphrase)

        // Wrong passphrase -> Failure
        val wrongPass = LocalBackupEngine.importJson(encrypted, passphrase = "wrong-password")
        assertTrue(wrongPass is BackupParseResult.Failure)

        // Correct passphrase -> Success
        val ok = LocalBackupEngine.importJson(encrypted, passphrase = "siraj-secret-pass")
        assertTrue(ok is BackupParseResult.Success)
        val success = ok as BackupParseResult.Success
        assertTrue(success.wasEncrypted)
        assertEquals("رسالة سرية مشفرة", success.state.chats.first().messages.first().text)

        // Tampered ciphertext -> GCM auth tag rejects
        val tampered = encrypted.replaceRange(encrypted.length - 12, encrypted.length - 8, "AAAA")
        assertTrue(LocalBackupEngine.importJson(tampered, passphrase = "siraj-secret-pass") is BackupParseResult.Failure)
    }
}
