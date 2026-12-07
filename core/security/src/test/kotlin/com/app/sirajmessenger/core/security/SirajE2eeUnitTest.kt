package com.app.sirajmessenger.core.security

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.security.GeneralSecurityException

class SirajE2eeUnitTest {

    @Test
    fun generatesValidEd25519SignedBundleAndRejectsTamperedPreKey() {
        val bob = SirajE2eeProtocol.generateIdentity(deviceId = "dev-bob-1", oneTimePreKeyCount = 5)
        val publicBundle = bob.toPublicBundle()

        assertTrue(SirajE2eeProtocol.verifyPeerBundleSignature(publicBundle))
        assertEquals(5, publicBundle.oneTimePreKeys.size)

        // Spoofing the Signed PreKey without Bob's Ed25519 private key MUST fail verification
        val attacker = SirajE2eeProtocol.generateIdentity(deviceId = "dev-eve")
        val tamperedBundle = publicBundle.copy(signedPreKeyPubB64 = attacker.signedPreKeyPubB64)
        assertFalse(SirajE2eeProtocol.verifyPeerBundleSignature(tamperedBundle))
    }

    @Test
    fun x3dhEncryptDecryptSupportsArabicUtf8AndChainRatchetForwardSecrecy() {
        val alice = SirajE2eeProtocol.generateIdentity(deviceId = "dev-alice")
        val bob = SirajE2eeProtocol.generateIdentity(deviceId = "dev-bob")
        val bobPub = bob.toPublicBundle()
        val convId = "11111111-2222-3333-4444-555555555555"
        val replayGuard = ReplayWindowTracker()

        val msg0 = "السلام عليكم يا سراج — رسالة مشفرة رقم 0 🔐"
        val wire0 = SirajE2eeProtocol.encryptMessage(msg0, alice, bobPub, convId, chainIndex = 0)
        val wire1 = SirajE2eeProtocol.encryptMessage(msg0, alice, bobPub, convId, chainIndex = 1)

        assertTrue(SirajE2eeProtocol.isE2eeWirePayload(wire0))
        assertFalse(wire0.contains("السلام"))
        // Identical plaintext under different chain steps MUST produce distinct ciphertexts
        assertNotEquals(wire0, wire1)

        assertEquals(msg0, SirajE2eeProtocol.decryptMessage(wire0, bob, convId, replayGuard))
        assertEquals(msg0, SirajE2eeProtocol.decryptMessage(wire1, bob, convId, replayGuard))
    }

    @Test(expected = GeneralSecurityException::class)
    fun rejectsReplayOfAlreadyDecryptedEnvelope() {
        val alice = SirajE2eeProtocol.generateIdentity(deviceId = "dev-alice")
        val bob = SirajE2eeProtocol.generateIdentity(deviceId = "dev-bob")
        val convId = "aaaaaaaa-bbbb-cccc-dddd-eeeeeeeeeeee"
        val replayGuard = ReplayWindowTracker()

        val wire = SirajE2eeProtocol.encryptMessage("One-time secret", alice, bob.toPublicBundle(), convId, chainIndex = 3)
        assertEquals("One-time secret", SirajE2eeProtocol.decryptMessage(wire, bob, convId, replayGuard))
        // Second decrypt with same replayGuard MUST throw GeneralSecurityException
        SirajE2eeProtocol.decryptMessage(wire, bob, convId, replayGuard)
    }

    @Test(expected = GeneralSecurityException::class)
    fun rejectsCrossConversationSubstitutionViaAadBinding() {
        val alice = SirajE2eeProtocol.generateIdentity(deviceId = "dev-alice")
        val bob = SirajE2eeProtocol.generateIdentity(deviceId = "dev-bob")

        val wire = SirajE2eeProtocol.encryptMessage(
            plaintext = "Bound to conv A",
            senderIdentity = alice,
            recipientBundle = bob.toPublicBundle(),
            conversationId = "conv-A",
            chainIndex = 0,
        )
        // Attempting to decrypt inside conv-B MUST fail AES-GCM AAD authentication
        SirajE2eeProtocol.decryptMessage(wire, bob, conversationId = "conv-B")
    }

    @Test(expected = GeneralSecurityException::class)
    fun rejectsWrongRecipientIdentity() {
        val alice = SirajE2eeProtocol.generateIdentity(deviceId = "dev-alice")
        val bob = SirajE2eeProtocol.generateIdentity(deviceId = "dev-bob")
        val charlie = SirajE2eeProtocol.generateIdentity(deviceId = "dev-charlie")

        val wire = SirajE2eeProtocol.encryptMessage("For Bob only", alice, bob.toPublicBundle(), "conv-1")
        SirajE2eeProtocol.decryptMessage(wire, charlie, "conv-1")
    }

    @Test
    fun safetyNumberIsSymmetric60DigitsAndFlagsKeyChange() {
        val alice = SirajE2eeProtocol.generateIdentity(deviceId = "dev-alice")
        val bob = SirajE2eeProtocol.generateIdentity(deviceId = "dev-bob")

        val fromAlice = SirajSafetyNumber.compute(
            localHandle = "@alice",
            localIdentityPubB64 = alice.identityDhPubB64,
            peerHandle = "@bob",
            peerIdentityPubB64 = bob.identityDhPubB64,
        )
        val fromBob = SirajSafetyNumber.compute(
            localHandle = "@bob",
            localIdentityPubB64 = bob.identityDhPubB64,
            peerHandle = "@alice",
            peerIdentityPubB64 = alice.identityDhPubB64,
        )

        assertEquals(12, fromAlice.groups.size)
        assertTrue(fromAlice.groups.all { it.length == 5 && it.all(Char::isDigit) })
        assertEquals(fromAlice.formatted60Digits, fromBob.formatted60Digits)
        assertFalse(fromAlice.peerVerified)
        assertFalse(fromAlice.keyChangedWarning)

        // Marking verified should match exact fingerprint
        val verified = SirajSafetyNumber.compute(
            localHandle = "@alice",
            localIdentityPubB64 = alice.identityDhPubB64,
            peerHandle = "@bob",
            peerIdentityPubB64 = bob.identityDhPubB64,
            previouslyVerifiedFormatted = fromAlice.formatted60Digits,
        )
        assertTrue(verified.peerVerified)
        assertFalse(verified.keyChangedWarning)

        // If Bob rotates identity keys, Alice gets an explicit keyChangedWarning
        val bobNew = SirajE2eeProtocol.generateIdentity(deviceId = "dev-bob-2")
        val afterKeyChange = SirajSafetyNumber.compute(
            localHandle = "@alice",
            localIdentityPubB64 = alice.identityDhPubB64,
            peerHandle = "@bob",
            peerIdentityPubB64 = bobNew.identityDhPubB64,
            previouslyVerifiedFormatted = fromAlice.formatted60Digits,
        )
        assertFalse(afterKeyChange.peerVerified)
        assertTrue(afterKeyChange.keyChangedWarning)
        assertNotEquals(fromAlice.formatted60Digits, afterKeyChange.formatted60Digits)
    }

    @Test
    fun consumedOpkDeletionAndPersistentReplayTrackerPreventReuseAfterRestart() {
        val alice = SirajE2eeProtocol.generateIdentity(deviceId = "dev-alice")
        val bob = SirajE2eeProtocol.generateIdentity(deviceId = "dev-bob", oneTimePreKeyCount = 2)
        val convId = "conv-opk-test"
        val tracker1 = ReplayWindowTracker()

        val wire = SirajE2eeProtocol.encryptMessage("OPK bound", alice, bob.toPublicBundle(), convId, chainIndex = 0)
        val result = SirajE2eeProtocol.decryptMessageWithMeta(wire, bob, convId, tracker1)
        assertEquals("OPK bound", result.plaintext)
        val consumedId = result.consumedOpkId
        assertTrue(consumedId != null)

        // Persist replay state across simulated restart
        val exported = tracker1.exportState()
        val tracker2 = ReplayWindowTracker().apply { importState(exported) }
        var replayBlocked = false
        try {
            SirajE2eeProtocol.decryptMessage(wire, bob, convId, tracker2)
        } catch (_: GeneralSecurityException) {
            replayBlocked = true
        }
        assertTrue("Persisted replay tracker must reject replayed envelope after restart", replayBlocked)

        // Delete consumed OPK from Bob's identity: even without replay tracker, decrypt MUST fail
        val bobAfterConsume = bob.copy(
            oneTimePreKeyPrivs = bob.oneTimePreKeyPrivs - consumedId!!,
            oneTimePreKeyPubs = bob.oneTimePreKeyPubs - consumedId,
        )
        var opkBlocked = false
        try {
            SirajE2eeProtocol.decryptMessage(wire, bobAfterConsume, convId, replayGuard = null)
        } catch (_: GeneralSecurityException) {
            opkBlocked = true
        }
        assertTrue("Deleted OPK private key must prevent re-decryption", opkBlocked)
    }

    @Test
    fun mediaCipherEncryptsBytesAndRejectsTamperedCiphertextOrAad() {
        val raw = "صورة خاصة مشفّرة قبل الرفع إلى siraj-media".toByteArray(Charsets.UTF_8)
        val aad = "conv-media-1".toByteArray(Charsets.UTF_8)
        val blob = SirajMediaCipher.encryptBytes(raw, aad)

        assertFalse(blob.ciphertext.contentEquals(raw))
        val restored = SirajMediaCipher.decryptBytes(blob.ciphertext, blob.keyB64, blob.sha256B64, aad)
        assertTrue(raw.contentEquals(restored))

        // Tampered ciphertext must fail SHA-256 integrity check
        val tampered = blob.ciphertext.copyOf().also { it[0] = (it[0].toInt() xor 0xFF).toByte() }
        var digestFailed = false
        try {
            SirajMediaCipher.decryptBytes(tampered, blob.keyB64, blob.sha256B64, aad)
        } catch (_: GeneralSecurityException) {
            digestFailed = true
        }
        assertTrue("Tampered encrypted media must be rejected", digestFailed)

        // Wrong conversation AAD must fail AES-GCM auth tag
        var aadFailed = false
        try {
            SirajMediaCipher.decryptBytes(blob.ciphertext, blob.keyB64, blob.sha256B64, "wrong-conv".toByteArray())
        } catch (_: GeneralSecurityException) {
            aadFailed = true
        }
        assertTrue("Wrong AAD must be rejected by AES-GCM", aadFailed)
    }

    @Test
    fun callSignalingAuthSignsDtlsFingerprintAndRejectsMitmOrExpiredTimestamp() {
        val alice = SirajE2eeProtocol.generateIdentity(deviceId = "dev-alice")
        val sampleSdp = """
            v=0
            o=- 12345 2 IN IP4 127.0.0.1
            a=fingerprint:sha-256 AA:BB:CC:DD:EE:FF:00:11:22:33:44:55:66:77:88:99:AA:BB:CC:DD:EE:FF:00:11:22:33:44:55:66:77:88:99
            m=audio 9 UDP/TLS/RTP/SAVPF 111
        """.trimIndent()
        val now = 1_750_000_000_000L
        val signed = SirajCallSignalingAuth.signSdpDtls(
            conversationId = "conv-call-1",
            kind = "offer",
            senderId = "uid-alice",
            sdp = sampleSdp,
            identitySignPrivB64 = alice.identitySignPrivB64,
            timestampMs = now,
        )
        assertTrue(signed != null)
        val (sigB64, ts) = signed!!

        assertTrue(
            SirajCallSignalingAuth.verifySdpDtls(
                conversationId = "conv-call-1",
                kind = "offer",
                senderId = "uid-alice",
                sdp = sampleSdp,
                sigB64 = sigB64,
                senderSignPubB64 = alice.identitySignPubB64,
                timestampMs = ts,
                nowMs = now + 5_000L,
            ),
        )

        // MITM altering DTLS fingerprint MUST fail verification
        val mitmSdp = sampleSdp.replace("AA:BB:CC", "FF:FF:FF")
        assertFalse(
            SirajCallSignalingAuth.verifySdpDtls(
                conversationId = "conv-call-1",
                kind = "offer",
                senderId = "uid-alice",
                sdp = mitmSdp,
                sigB64 = sigB64,
                senderSignPubB64 = alice.identitySignPubB64,
                timestampMs = ts,
                nowMs = now + 5_000L,
            ),
        )

        // Expired replay timestamp (> 5 min skew) MUST fail verification
        assertFalse(
            SirajCallSignalingAuth.verifySdpDtls(
                conversationId = "conv-call-1",
                kind = "offer",
                senderId = "uid-alice",
                sdp = sampleSdp,
                sigB64 = sigB64,
                senderSignPubB64 = alice.identitySignPubB64,
                timestampMs = ts,
                nowMs = now + 400_000L,
            ),
        )
    }

    @Test
    fun lanAeadEncryptsFramesAndRejectsWrongRoomCode() {
        val json = """{"id":"1","sender":"أحمد","text":"رسالة عبر الشبكة المحلية"}"""
        val encrypted = SirajLanAead.encryptFrame("SIRAJ-4821", json)
        assertTrue(encrypted.startsWith(SirajLanAead.FRAME_PREFIX))
        assertFalse(encrypted.contains("الشبكة المحلية"))
        assertEquals(json, SirajLanAead.decryptFrame("siraj-4821", encrypted))

        var failed = false
        try {
            SirajLanAead.decryptFrame("SIRAJ-9999", encrypted)
        } catch (_: GeneralSecurityException) {
            failed = true
        }
        assertTrue("Wrong room code must fail AES-GCM auth tag", failed)
    }
}
