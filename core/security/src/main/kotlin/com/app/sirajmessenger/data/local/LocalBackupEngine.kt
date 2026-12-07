package com.app.sirajmessenger.data.local

import com.app.sirajmessenger.core.security.SirajAesGcmCrypto
import com.app.sirajmessenger.data.model.SIRAJ_SCHEMA_VERSION
import com.app.sirajmessenger.data.model.SirajBackupEnvelope
import com.app.sirajmessenger.data.model.SirajBackupStats
import com.app.sirajmessenger.data.model.SirajEncryptedBackupEnvelope
import com.app.sirajmessenger.data.model.SirajState
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import java.security.MessageDigest

sealed class BackupParseResult {
    data class Success(
        val state: SirajState,
        val stats: SirajBackupStats,
        val exportedAtMs: Long,
        val wasEncrypted: Boolean = false,
    ) : BackupParseResult()

    data class NeedsPassphrase(val stats: SirajBackupStats) : BackupParseResult()
    data class Failure(val error: String) : BackupParseResult()
}

object LocalBackupEngine {
    val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
        prettyPrint = true
    }

    private val compactJson = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
        prettyPrint = false
    }

    fun computeSha256Checksum(payload: String): String =
        "sha256:" + MessageDigest.getInstance("SHA-256")
            .digest(payload.toByteArray(Charsets.UTF_8))
            .joinToString("") { "%02x".format(it) }

    fun computeLegacyChecksum(payload: String): String {
        var h1 = 0x811c9dc5.toInt()
        var h2 = 0x9e3779b9.toInt()
        for (i in payload.indices) {
            val code = payload[i].code
            h1 = (h1 xor code) * 0x01000193
            h2 = (h2 xor (code + ((i + 1) and 0xff))) * 0x85ebca6b.toInt()
        }
        return "%08x%08x".format(h1, h2)
    }

    fun computeStats(state: SirajState): SirajBackupStats = SirajBackupStats(
        chats = state.chats.size,
        messages = state.chats.sumOf { it.messages.size },
        posts = state.posts.size,
    )

    fun exportJson(state: SirajState, exportedAtMs: Long = System.currentTimeMillis()): String {
        val normalized = state.copy(schemaVersion = SIRAJ_SCHEMA_VERSION)
        val payload = compactJson.encodeToString(normalized)
        val envelope = SirajBackupEnvelope(
            format = "siraj-backup",
            version = SIRAJ_SCHEMA_VERSION,
            exportedAtMs = exportedAtMs,
            stats = computeStats(normalized),
            checksum = computeSha256Checksum(payload),
            data = normalized,
        )
        return json.encodeToString(envelope)
    }

    /**
     * Exports a password-encrypted AES-256-GCM backup (PBKDF2-HMAC-SHA256 120k iterations).
     */
    fun exportEncryptedJson(
        state: SirajState,
        passphrase: String,
        exportedAtMs: Long = System.currentTimeMillis(),
    ): String {
        require(passphrase.length >= 6) { "كلمة مرور النسخة المشفّرة يجب أن تكون 6 أحرف على الأقل." }
        val normalized = state.copy(schemaVersion = SIRAJ_SCHEMA_VERSION)
        val payload = compactJson.encodeToString(normalized)
        val encrypted = SirajAesGcmCrypto.encryptWithPassphrase(payload, passphrase)
        val envelope = SirajEncryptedBackupEnvelope(
            format = "siraj-encrypted-backup",
            version = SIRAJ_SCHEMA_VERSION,
            iterations = encrypted.iterations,
            exportedAtMs = exportedAtMs,
            stats = computeStats(normalized),
            saltBase64 = encrypted.saltBase64,
            ivBase64 = encrypted.ivBase64,
            ciphertextBase64 = encrypted.ciphertextBase64,
        )
        return json.encodeToString(envelope)
    }

    fun importJson(raw: String, passphrase: String? = null): BackupParseResult {
        val format = runCatching {
            json.parseToJsonElement(raw).jsonObject["format"]?.jsonPrimitive?.contentOrNull
        }.getOrNull()

        if (format == "siraj-encrypted-backup") {
            val encryptedEnvelope = runCatching {
                json.decodeFromString<SirajEncryptedBackupEnvelope>(raw)
            }.getOrElse {
                return BackupParseResult.Failure("ملف النسخة المشفّرة غير صالح أو تالف.")
            }
            if (passphrase.isNullOrBlank()) {
                return BackupParseResult.NeedsPassphrase(encryptedEnvelope.stats)
            }
            val decryptedJson = runCatching {
                SirajAesGcmCrypto.decryptWithPassphrase(
                    SirajAesGcmCrypto.EncryptedPayload(
                        saltBase64 = encryptedEnvelope.saltBase64,
                        ivBase64 = encryptedEnvelope.ivBase64,
                        ciphertextBase64 = encryptedEnvelope.ciphertextBase64,
                        iterations = encryptedEnvelope.iterations,
                    ),
                    passphrase = passphrase,
                )
            }.getOrElse {
                return BackupParseResult.Failure("تعذر فك تشفير النسخة الاحتياطية؛ تأكد من كلمة المرور أو سلامة الملف.")
            }
            val restored = runCatching {
                compactJson.decodeFromString<SirajState>(decryptedJson)
            }.getOrElse {
                return BackupParseResult.Failure("محتوى النسخة المفكّكة تالف ولا يمكن قراءته.")
            }
            val clean = restored.copy(schemaVersion = SIRAJ_SCHEMA_VERSION)
            return BackupParseResult.Success(
                state = clean,
                stats = computeStats(clean),
                exportedAtMs = encryptedEnvelope.exportedAtMs,
                wasEncrypted = true,
            )
        }

        val envelope = try {
            json.decodeFromString<SirajBackupEnvelope>(raw)
        } catch (_: Exception) {
            return BackupParseResult.Failure("الملف ليس نسخة احتياطية صالحة بصيغة سراج JSON.")
        }

        if (envelope.format != "siraj-backup") {
            return BackupParseResult.Failure("صيغة الملف غير مدعومة كنسخة احتياطية من سراج.")
        }

        val serializedData = compactJson.encodeToString(envelope.data)
        if (envelope.checksum.isNotBlank()) {
            val expected = if (envelope.checksum.startsWith("sha256:")) {
                computeSha256Checksum(serializedData)
            } else {
                computeLegacyChecksum(serializedData)
            }
            if (envelope.checksum != expected) {
                return BackupParseResult.Failure("فشل التحقق من سلامة الملف؛ ربما يكون تالفاً أو معدّلاً.")
            }
        }

        val cleanState = envelope.data.copy(schemaVersion = SIRAJ_SCHEMA_VERSION)
        return BackupParseResult.Success(
            state = cleanState,
            stats = computeStats(cleanState),
            exportedAtMs = envelope.exportedAtMs,
            wasEncrypted = false,
        )
    }
}
