package com.app.sirajmessenger.core.security

import com.app.sirajmessenger.data.local.LocalBackupEngine
import com.app.sirajmessenger.data.model.E2eePrivateIdentity
import com.app.sirajmessenger.data.model.E2eePublicKeyBundle
import com.app.sirajmessenger.data.model.E2eeWireEnvelope
import com.app.sirajmessenger.data.model.SafetyNumberInfo
import com.app.sirajmessenger.data.model.normalizeSirajHandle
import com.google.crypto.tink.subtle.AesGcmJce
import com.google.crypto.tink.subtle.Ed25519Sign
import com.google.crypto.tink.subtle.Ed25519Verify
import com.google.crypto.tink.subtle.Hkdf
import com.google.crypto.tink.subtle.X25519
import kotlinx.serialization.encodeToString
import java.security.GeneralSecurityException
import java.security.MessageDigest
import java.util.Locale

/**
 * Siraj End-to-End Encryption (E2EE) Protocol Layer (Milestone 6).
 *
 * Built exclusively on Google Tink audited cryptographic primitives (zero custom crypto):
 * - Key agreement: RFC 7748 X25519 (Curve25519 ECDH)
 * - Identity signatures: RFC 8032 Ed25519 (Signed PreKey authentication)
 * - Key derivation & chain ratchet: RFC 5869 HKDF-HMAC-SHA256
 * - Authenticated encryption: AES-256-GCM AEAD with strict context AAD binding
 *
 * Honesty note: While every underlying primitive is an audited Google Tink standard,
 * the Siraj protocol composition itself should undergo an independent third-party
 * cryptographic audit prior to claiming certified production E2EE guarantees.
 */
object SirajE2eeProtocol {
    const val WIRE_PREFIX = "siraj-e2ee:v1:"
    private const val HKDF_ALGO = "HMACSHA256"
    private val ROOT_SALT = ByteArray(32) { 0x53 } // Fixed domain-separated salt for X3DH root KDF
    private val ROOT_INFO = "Siraj-X3DH-v1-RootKey".toByteArray(Charsets.UTF_8)
    private val CHAIN_STEP_INFO = "Siraj-ChainRatchet-v1-NextChain".toByteArray(Charsets.UTF_8)
    private val MSG_KEY_INFO = "Siraj-ChainRatchet-v1-MsgKey".toByteArray(Charsets.UTF_8)
    private val SPK_SIG_DOMAIN = "Siraj-SPK-v1:".toByteArray(Charsets.UTF_8)

    /**
     * Generates a fresh per-device cryptographic identity bundle:
     * - Long-term X25519 identity keypair
     * - Long-term Ed25519 signing keypair
     * - Signed PreKey (X25519) authenticated by Ed25519
     * - Batch of one-time X25519 prekeys
     */
    fun generateIdentity(
        deviceId: String,
        oneTimePreKeyCount: Int = 10,
        signedPreKeyId: Int = 1,
    ): E2eePrivateIdentity {
        val idDhPriv = X25519.generatePrivateKey()
        val idDhPub = X25519.publicFromPrivate(idDhPriv)

        val signPair = Ed25519Sign.KeyPair.newKeyPair()
        val idSignPriv = signPair.privateKey
        val idSignPub = signPair.publicKey

        val spkPriv = X25519.generatePrivateKey()
        val spkPub = X25519.publicFromPrivate(spkPriv)
        val spkSig = Ed25519Sign(idSignPriv).sign(SPK_SIG_DOMAIN + spkPub)

        val opkPrivs = LinkedHashMap<Int, String>(oneTimePreKeyCount)
        val opkPubs = LinkedHashMap<Int, String>(oneTimePreKeyCount)
        for (i in 1..oneTimePreKeyCount) {
            val priv = X25519.generatePrivateKey()
            val pub = X25519.publicFromPrivate(priv)
            opkPrivs[i] = SirajBase64.encode(priv)
            opkPubs[i] = SirajBase64.encode(pub)
        }

        return E2eePrivateIdentity(
            deviceId = deviceId,
            identityDhPrivB64 = SirajBase64.encode(idDhPriv),
            identityDhPubB64 = SirajBase64.encode(idDhPub),
            identitySignPrivB64 = SirajBase64.encode(idSignPriv),
            identitySignPubB64 = SirajBase64.encode(idSignPub),
            signedPreKeyId = signedPreKeyId,
            signedPreKeyPrivB64 = SirajBase64.encode(spkPriv),
            signedPreKeyPubB64 = SirajBase64.encode(spkPub),
            signedPreKeySigB64 = SirajBase64.encode(spkSig),
            oneTimePreKeyPrivs = opkPrivs,
            oneTimePreKeyPubs = opkPubs,
        )
    }

    /**
     * Verifies that a peer's Signed PreKey was genuinely signed by their Ed25519 identity key.
     */
    fun verifyPeerBundleSignature(bundle: E2eePublicKeyBundle): Boolean = runCatching {
        val signPub = SirajBase64.decode(bundle.identitySignPubB64)
        val spkPub = SirajBase64.decode(bundle.signedPreKeyPubB64)
        val spkSig = SirajBase64.decode(bundle.signedPreKeySigB64)
        Ed25519Verify(signPub).verify(spkSig, SPK_SIG_DOMAIN + spkPub)
        true
    }.getOrDefault(false)

    /**
     * Encrypts a plaintext message for a verified recipient bundle using X3DH key agreement,
     * symmetric chain ratcheting up to [chainIndex], and AES-256-GCM AEAD bound to conversation metadata.
     */
    fun encryptMessage(
        plaintext: String,
        senderIdentity: E2eePrivateIdentity,
        recipientBundle: E2eePublicKeyBundle,
        conversationId: String,
        chainIndex: Int = 0,
    ): String {
        require(chainIndex >= 0) { "chainIndex must be non-negative" }
        if (!verifyPeerBundleSignature(recipientBundle)) {
            throw GeneralSecurityException("Recipient Signed PreKey signature verification failed")
        }

        val senderIdDhPriv = SirajBase64.decode(senderIdentity.identityDhPrivB64)
        val recipientIdDhPub = SirajBase64.decode(recipientBundle.identityDhPubB64)
        val recipientSpkPub = SirajBase64.decode(recipientBundle.signedPreKeyPubB64)

        val ephemeralPriv = X25519.generatePrivateKey()
        val ephemeralPub = X25519.publicFromPrivate(ephemeralPriv)

        val opk = recipientBundle.oneTimePreKeys.firstOrNull()
        val opkPub = opk?.let { SirajBase64.decode(it.publicKeyB64) }

        val dh1 = X25519.computeSharedSecret(senderIdDhPriv, recipientSpkPub)
        val dh2 = X25519.computeSharedSecret(ephemeralPriv, recipientIdDhPub)
        val dh3 = X25519.computeSharedSecret(ephemeralPriv, recipientSpkPub)
        val dh4 = opkPub?.let { X25519.computeSharedSecret(ephemeralPriv, it) }

        val ikm = concatBytes(dh1, dh2, dh3, dh4)
        val rootKey = Hkdf.computeHkdf(HKDF_ALGO, ikm, ROOT_SALT, ROOT_INFO, 32)
        val messageKey = deriveRatchetMessageKey(rootKey, chainIndex)
        val aad = buildAad(
            conversationId = conversationId,
            senderDeviceId = senderIdentity.deviceId,
            senderIdentityDhPubB64 = senderIdentity.identityDhPubB64,
            recipientIdentityDhPubB64 = recipientBundle.identityDhPubB64,
            chainIndex = chainIndex,
        )

        return try {
            val ciphertext = AesGcmJce(messageKey).encrypt(
                plaintext.toByteArray(Charsets.UTF_8),
                aad,
            )
            val envelope = E2eeWireEnvelope(
                v = 1,
                senderDeviceId = senderIdentity.deviceId,
                senderIdentityDhPubB64 = senderIdentity.identityDhPubB64,
                ephemeralDhPubB64 = SirajBase64.encode(ephemeralPub),
                recipientSignedPreKeyId = recipientBundle.signedPreKeyId,
                recipientOneTimePreKeyId = opk?.id,
                chainIndex = chainIndex,
                ciphertextB64 = SirajBase64.encode(ciphertext),
            )
            WIRE_PREFIX + SirajBase64.encode(
                LocalBackupEngine.json.encodeToString(envelope).toByteArray(Charsets.UTF_8),
            )
        } finally {
            senderIdDhPriv.fill(0)
            ephemeralPriv.fill(0)
            ikm.fill(0)
            rootKey.fill(0)
            messageKey.fill(0)
        }
    }

    data class DecryptResult(
        val plaintext: String,
        val consumedOpkId: Int? = null,
        val senderIdentityDhPubB64: String,
    )

    /**
     * Decrypts a Siraj E2EE wire payload and returns metadata including any consumed One-Time PreKey ID
     * so callers can immediately delete that OPK private key from storage (C-04 hardening).
     */
    fun decryptMessageWithMeta(
        wirePayload: String,
        recipientIdentity: E2eePrivateIdentity,
        conversationId: String,
        replayGuard: ReplayWindowTracker? = null,
    ): DecryptResult {
        if (!isE2eeWirePayload(wirePayload)) {
            throw IllegalArgumentException("Payload is not a Siraj E2EE envelope")
        }
        val envelopeJson = String(
            SirajBase64.decode(wirePayload.removePrefix(WIRE_PREFIX)),
            Charsets.UTF_8,
        )
        val envelope = LocalBackupEngine.json.decodeFromString<E2eeWireEnvelope>(envelopeJson)
        if (envelope.v != 1) {
            throw GeneralSecurityException("Unsupported E2EE protocol version: ${envelope.v}")
        }
        if (envelope.recipientSignedPreKeyId != recipientIdentity.signedPreKeyId) {
            throw GeneralSecurityException("Unknown recipient signedPreKeyId=${envelope.recipientSignedPreKeyId}")
        }

        val replayKey = "${conversationId}:${envelope.senderDeviceId}:${envelope.ephemeralDhPubB64}"
        if (replayGuard != null && replayGuard.hasSeen(replayKey, envelope.chainIndex)) {
            throw GeneralSecurityException("Replay attack detected for chainIndex=${envelope.chainIndex}")
        }

        val recipientIdDhPriv = SirajBase64.decode(recipientIdentity.identityDhPrivB64)
        val recipientSpkPriv = SirajBase64.decode(recipientIdentity.signedPreKeyPrivB64)
        val senderIdDhPub = SirajBase64.decode(envelope.senderIdentityDhPubB64)
        val senderEphemeralPub = SirajBase64.decode(envelope.ephemeralDhPubB64)

        val opkPriv = envelope.recipientOneTimePreKeyId?.let { opkId ->
            val b64 = recipientIdentity.oneTimePreKeyPrivs[opkId]
                ?: throw GeneralSecurityException("Missing one-time prekey id=$opkId")
            SirajBase64.decode(b64)
        }

        val dh1 = X25519.computeSharedSecret(recipientSpkPriv, senderIdDhPub)
        val dh2 = X25519.computeSharedSecret(recipientIdDhPriv, senderEphemeralPub)
        val dh3 = X25519.computeSharedSecret(recipientSpkPriv, senderEphemeralPub)
        val dh4 = opkPriv?.let { X25519.computeSharedSecret(it, senderEphemeralPub) }

        val ikm = concatBytes(dh1, dh2, dh3, dh4)
        val rootKey = Hkdf.computeHkdf(HKDF_ALGO, ikm, ROOT_SALT, ROOT_INFO, 32)
        val messageKey = deriveRatchetMessageKey(rootKey, envelope.chainIndex)
        val aad = buildAad(
            conversationId = conversationId,
            senderDeviceId = envelope.senderDeviceId,
            senderIdentityDhPubB64 = envelope.senderIdentityDhPubB64,
            recipientIdentityDhPubB64 = recipientIdentity.identityDhPubB64,
            chainIndex = envelope.chainIndex,
        )

        return try {
            val plaintextBytes = AesGcmJce(messageKey).decrypt(
                SirajBase64.decode(envelope.ciphertextB64),
                aad,
            )
            replayGuard?.markSeen(replayKey, envelope.chainIndex)
            DecryptResult(
                plaintext = String(plaintextBytes, Charsets.UTF_8),
                consumedOpkId = envelope.recipientOneTimePreKeyId,
                senderIdentityDhPubB64 = envelope.senderIdentityDhPubB64,
            )
        } finally {
            recipientIdDhPriv.fill(0)
            recipientSpkPriv.fill(0)
            opkPriv?.fill(0)
            ikm.fill(0)
            rootKey.fill(0)
            messageKey.fill(0)
        }
    }

    /**
     * Decrypts a Siraj E2EE wire payload and optionally enforces monotonic replay protection via [replayGuard].
     */
    fun decryptMessage(
        wirePayload: String,
        recipientIdentity: E2eePrivateIdentity,
        conversationId: String,
        replayGuard: ReplayWindowTracker? = null,
    ): String = decryptMessageWithMeta(
        wirePayload = wirePayload,
        recipientIdentity = recipientIdentity,
        conversationId = conversationId,
        replayGuard = replayGuard,
    ).plaintext

    fun isE2eeWirePayload(text: String): Boolean = text.startsWith(WIRE_PREFIX)

    private fun deriveRatchetMessageKey(rootKey: ByteArray, chainIndex: Int): ByteArray {
        var chainKey = rootKey.copyOf()
        repeat(chainIndex) {
            val next = Hkdf.computeHkdf(HKDF_ALGO, chainKey, ByteArray(0), CHAIN_STEP_INFO, 32)
            chainKey.fill(0)
            chainKey = next
        }
        val msgKey = Hkdf.computeHkdf(HKDF_ALGO, chainKey, ByteArray(0), MSG_KEY_INFO, 32)
        chainKey.fill(0)
        return msgKey
    }

    private fun buildAad(
        conversationId: String,
        senderDeviceId: String,
        senderIdentityDhPubB64: String,
        recipientIdentityDhPubB64: String,
        chainIndex: Int,
    ): ByteArray =
        "v1|$conversationId|$senderDeviceId|$senderIdentityDhPubB64|$recipientIdentityDhPubB64|$chainIndex"
            .toByteArray(Charsets.UTF_8)

    private fun concatBytes(vararg arrays: ByteArray?): ByteArray {
        val total = arrays.sumOf { it?.size ?: 0 }
        val out = ByteArray(total)
        var offset = 0
        for (arr in arrays) {
            if (arr != null) {
                System.arraycopy(arr, 0, out, offset, arr.size)
                offset += arr.size
            }
        }
        return out
    }
}

/**
 * Bounded replay window tracker with export/import persistence support (C-04 hardening)
 * to reject replayed (sender, ephemeral, chainIndex) envelopes across process restarts.
 */
class ReplayWindowTracker(
    private val maxTrackedKeys: Int = 2048,
    private val onUpdated: ((Map<String, List<Int>>) -> Unit)? = null,
) {
    private val seen = LinkedHashMap<String, MutableSet<Int>>(64, 0.75f, true)

    @Synchronized
    fun hasSeen(sessionKey: String, chainIndex: Int): Boolean =
        seen[sessionKey]?.contains(chainIndex) == true

    @Synchronized
    fun markSeen(sessionKey: String, chainIndex: Int) {
        val bucket = seen.getOrPut(sessionKey) { HashSet() }
        val added = bucket.add(chainIndex)
        while (seen.size > maxTrackedKeys) {
            val oldest = seen.entries.iterator().next().key
            seen.remove(oldest)
        }
        if (added) {
            onUpdated?.invoke(exportState())
        }
    }

    @Synchronized
    fun exportState(): Map<String, List<Int>> =
        seen.entries.associate { (k, v) -> k to v.sorted() }

    @Synchronized
    fun importState(saved: Map<String, List<Int>>) {
        seen.clear()
        saved.entries.take(maxTrackedKeys).forEach { (k, indices) ->
            if (indices.isNotEmpty()) {
                seen[k] = indices.toMutableSet()
            }
        }
    }
}

/**
 * C-01 client-side attachment encryption using Google Tink's standard AesGcmJce (AES-256-GCM
 * with random 256-bit key, random 96-bit IV, 128-bit tag) + SHA-256 ciphertext integrity digest.
 * The random key and digest travel inside the E2EE message envelope; Storage holds ciphertext only.
 */
object SirajMediaCipher {
    private val secureRandom = java.security.SecureRandom()

    data class EncryptedBlob(
        val ciphertext: ByteArray,
        val keyB64: String,
        val sha256B64: String,
    )

    fun encryptBytes(plaintext: ByteArray, associatedData: ByteArray = ByteArray(0)): EncryptedBlob {
        val key = ByteArray(32).also { secureRandom.nextBytes(it) }
        return try {
            val ciphertext = AesGcmJce(key).encrypt(plaintext, associatedData)
            val digest = MessageDigest.getInstance("SHA-256").digest(ciphertext)
            EncryptedBlob(
                ciphertext = ciphertext,
                keyB64 = SirajBase64.encode(key),
                sha256B64 = SirajBase64.encode(digest),
            )
        } finally {
            key.fill(0)
        }
    }

    fun decryptBytes(
        ciphertext: ByteArray,
        keyB64: String,
        expectedSha256B64: String,
        associatedData: ByteArray = ByteArray(0),
    ): ByteArray {
        val actualDigest = MessageDigest.getInstance("SHA-256").digest(ciphertext)
        val expectedDigest = SirajBase64.decode(expectedSha256B64)
        if (!MessageDigest.isEqual(actualDigest, expectedDigest)) {
            throw GeneralSecurityException("Encrypted media SHA-256 digest mismatch")
        }
        val key = SirajBase64.decode(keyB64)
        if (key.size != 32) {
            key.fill(0)
            throw GeneralSecurityException("Invalid AES-256 media key length")
        }
        return try {
            AesGcmJce(key).decrypt(ciphertext, associatedData)
        } finally {
            key.fill(0)
        }
    }
}

/**
 * C-05 WebRTC DTLS fingerprint authentication using Google Tink Ed25519Sign / Ed25519Verify.
 * Signs the canonical tuple (conversationId | kind | senderId | dtlsFingerprint | timestampMs)
 * so a rogue broadcast relay or MITM cannot silently substitute the DTLS certificate fingerprint.
 */
object SirajCallSignalingAuth {
    private val FINGERPRINT_REGEX = Regex("""(?im)^a=fingerprint:(sha-256\s+[0-9a-f:]+)\s*$""")
    const val DEFAULT_MAX_SKEW_MS: Long = 300_000L

    fun extractDtlsFingerprint(sdp: String?): String? {
        if (sdp.isNullOrBlank()) return null
        val match = FINGERPRINT_REGEX.find(sdp) ?: return null
        return match.groupValues[1].trim().uppercase(Locale.US)
    }

    fun signSdpDtls(
        conversationId: String,
        kind: String,
        senderId: String,
        sdp: String,
        identitySignPrivB64: String,
        timestampMs: Long = System.currentTimeMillis(),
    ): Pair<String, Long>? {
        val fp = extractDtlsFingerprint(sdp) ?: return null
        val canonical = buildCanonicalPayload(conversationId, kind, senderId, fp, timestampMs)
        val priv = SirajBase64.decode(identitySignPrivB64)
        return try {
            val sig = Ed25519Sign(priv).sign(canonical)
            SirajBase64.encode(sig) to timestampMs
        } finally {
            priv.fill(0)
        }
    }

    fun verifySdpDtls(
        conversationId: String,
        kind: String,
        senderId: String,
        sdp: String,
        sigB64: String,
        senderSignPubB64: String,
        timestampMs: Long,
        nowMs: Long = System.currentTimeMillis(),
        maxSkewMs: Long = DEFAULT_MAX_SKEW_MS,
    ): Boolean = runCatching {
        if (kotlin.math.abs(nowMs - timestampMs) > maxSkewMs) return false
        val fp = extractDtlsFingerprint(sdp) ?: return false
        val canonical = buildCanonicalPayload(conversationId, kind, senderId, fp, timestampMs)
        val pub = SirajBase64.decode(senderSignPubB64)
        val sig = SirajBase64.decode(sigB64)
        Ed25519Verify(pub).verify(sig, canonical)
        true
    }.getOrDefault(false)

    private fun buildCanonicalPayload(
        conversationId: String,
        kind: String,
        senderId: String,
        fingerprint: String,
        timestampMs: Long,
    ): ByteArray =
        "siraj-call-dtls-v1|$conversationId|$kind|$senderId|$fingerprint|$timestampMs"
            .toByteArray(Charsets.UTF_8)
}

/**
 * Symmetric 60-digit Safety Number generator (12 groups × 5 digits) using iterated SHA-512
 * over canonicalized (handle, identityPublicKey) pairs. Both parties compute the exact
 * same 60-digit fingerprint regardless of ordering, and any key change alters it completely.
 */
object SirajSafetyNumber {
    private const val ITERATIONS = 5200

    fun compute(
        localHandle: String,
        localIdentityPubB64: String,
        peerHandle: String,
        peerIdentityPubB64: String,
        previouslyVerifiedFormatted: String? = null,
    ): SafetyNumberInfo {
        val a = canonicalPair(localHandle, localIdentityPubB64)
        val b = canonicalPair(peerHandle, peerIdentityPubB64)
        val (first, second) = if (a <= b) a to b else b to a

        val part1 = iteratedDigest30Digits(first)
        val part2 = iteratedDigest30Digits(second)
        val all60 = part1 + part2
        val groups = all60.chunked(5)
        val formatted = groups.joinToString(" ")
        val normalizedPeer = normalizeSirajHandle(peerHandle).ifBlank { peerHandle.trim() }

        return SafetyNumberInfo(
            peerHandle = normalizedPeer,
            formatted60Digits = formatted,
            groups = groups,
            qrPayload = "siraj://verify?peer=${normalizedPeer.trimStart('@')}&fp=${all60.take(32)}",
            peerVerified = previouslyVerifiedFormatted != null && previouslyVerifiedFormatted == formatted,
            keyChangedWarning = previouslyVerifiedFormatted != null && previouslyVerifiedFormatted != formatted,
        )
    }

    private fun canonicalPair(handle: String, pubB64: String): String {
        val norm = normalizeSirajHandle(handle).ifBlank { handle.trim().lowercase(Locale.ROOT) }
        return "$norm|$pubB64"
    }

    private fun iteratedDigest30Digits(seed: String): String {
        val md = MessageDigest.getInstance("SHA-512")
        val seedBytes = seed.toByteArray(Charsets.UTF_8)
        var hash = md.digest(byteArrayOf(0x00, 0x01) + seedBytes)
        repeat(ITERATIONS - 1) {
            md.reset()
            md.update(hash)
            md.update(seedBytes)
            hash = md.digest()
        }
        val sb = StringBuilder(30)
        for (i in 0 until 6) {
            val offset = i * 5
            val chunk = ((hash[offset].toLong() and 0xFFL) shl 32) or
                ((hash[offset + 1].toLong() and 0xFFL) shl 24) or
                ((hash[offset + 2].toLong() and 0xFFL) shl 16) or
                ((hash[offset + 3].toLong() and 0xFFL) shl 8) or
                (hash[offset + 4].toLong() and 0xFFL)
            sb.append(String.format(Locale.US, "%05d", chunk % 100_000L))
        }
        return sb.toString()
    }
}

/**
 * Authenticated encryption for offline Local-Area / Bluetooth room frames (Milestone 6 & 8).
 * Derives a 256-bit room key via HKDF-SHA256 from the shared room code and authenticates
 * every frame with AES-256-GCM using the room code + protocol version as AAD.
 */
object SirajLanAead {
    const val FRAME_PREFIX = "enc1:"
    private val SALT = "Siraj-OfflineRoom-v1-Salt".toByteArray(Charsets.UTF_8)
    private val INFO = "Siraj-OfflineRoom-v1-AES256GCM".toByteArray(Charsets.UTF_8)

    fun deriveRoomKey(roomCode: String): ByteArray {
        val clean = roomCode.trim().uppercase(Locale.ROOT)
        require(clean.length >= 4) { "Room code must be at least 4 characters" }
        return Hkdf.computeHkdf("HMACSHA256", clean.toByteArray(Charsets.UTF_8), SALT, INFO, 32)
    }

    fun encryptFrame(roomCode: String, plaintextJson: String): String {
        val key = deriveRoomKey(roomCode)
        val aad = "siraj-offline-v1|${roomCode.trim().uppercase(Locale.ROOT)}".toByteArray(Charsets.UTF_8)
        return try {
            val ct = AesGcmJce(key).encrypt(plaintextJson.toByteArray(Charsets.UTF_8), aad)
            FRAME_PREFIX + SirajBase64.encode(ct)
        } finally {
            key.fill(0)
        }
    }

    fun decryptFrame(roomCode: String, wireFrame: String): String {
        require(wireFrame.startsWith(FRAME_PREFIX)) { "Frame is not AEAD-encrypted" }
        val key = deriveRoomKey(roomCode)
        val aad = "siraj-offline-v1|${roomCode.trim().uppercase(Locale.ROOT)}".toByteArray(Charsets.UTF_8)
        return try {
            val ct = SirajBase64.decode(wireFrame.removePrefix(FRAME_PREFIX))
            String(AesGcmJce(key).decrypt(ct, aad), Charsets.UTF_8)
        } finally {
            key.fill(0)
        }
    }
}
