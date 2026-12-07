package com.app.sirajmessenger.data.model

import kotlinx.serialization.Serializable

const val SIRAJ_SCHEMA_VERSION = 5
const val SELF_NOTES_CHAT_ID = "siraj-self-notes"

@Serializable
enum class AppThemeMode {
    LIGHT,
    DARK,
    AMOLED,
}

@Serializable
enum class SirajAccentPreset {
    AMBER,
    EMERALD,
    COBALT,
    ROSE,
}

@Serializable
enum class AppLanguage {
    ARABIC,
    ENGLISH,
}

@Serializable
enum class MessageDeliveryStatus {
    PENDING,
    SENT,
    DELIVERED,
    READ,
    FAILED,
}

@Serializable
data class UserProfile(
    val name: String = "",
    val sirajId: String = "",
    val email: String = "",
    val onboarded: Boolean = false,
    val level: Int = 1,
    val xp: Int = 0,
    val xpToNext: Int = 100,
)

@Serializable
data class ReplyReference(
    val id: String,
    val text: String,
    val fromMe: Boolean,
)

@Serializable
enum class MediaAttachmentType {
    IMAGE,
    AUDIO,
    FILE,
    VIDEO,
}

@Serializable
data class MediaAttachment(
    val type: MediaAttachmentType,
    val fileName: String,
    val mimeType: String,
    val sizeBytes: Long = 0L,
    val localPath: String? = null,
    val remoteUrl: String? = null,
    val durationSec: Int = 0,
    val waveform: List<Int> = emptyList(),
    // Additive C-01 encrypted-media fields (null for legacy unencrypted attachments)
    val mediaKeyB64: String? = null,
    val mediaSha256B64: String? = null,
)

@Serializable
data class ChatMessage(
    val id: String,
    val fromMe: Boolean,
    val text: String,
    val createdAtLabel: String,
    val createdAtMs: Long = System.currentTimeMillis(),
    val replyTo: ReplyReference? = null,
    val reactions: List<String> = emptyList(),
    val saved: Boolean = false,
    val pinned: Boolean = false,
    val expiresAtMs: Long? = null,
    val deliveryStatus: MessageDeliveryStatus = MessageDeliveryStatus.SENT,
    val editedAtMs: Long? = null,
    val clientMsgId: String? = null,
    val attachment: MediaAttachment? = null,
)

@Serializable
enum class GroupRole {
    OWNER,
    ADMIN,
    MODERATOR,
    MEMBER,
}

@Serializable
data class GroupMember(
    val handle: String,
    val displayName: String,
    val role: GroupRole = GroupRole.MEMBER,
    val joinedAtMs: Long = System.currentTimeMillis(),
)

@Serializable
data class SirajGroupInfo(
    val groupId: String,
    val title: String,
    val description: String = "",
    val inviteCode: String = "",
    val isPublic: Boolean = false,
    val pinnedAnnouncement: String = "",
    val myRole: GroupRole = GroupRole.OWNER,
    val members: List<GroupMember> = emptyList(),
)

object GroupRbac {
    fun canManageMembers(role: GroupRole): Boolean = role == GroupRole.OWNER || role == GroupRole.ADMIN
    fun canPinAnnouncement(role: GroupRole): Boolean =
        role == GroupRole.OWNER || role == GroupRole.ADMIN || role == GroupRole.MODERATOR
    fun canDeleteOthersMessages(role: GroupRole): Boolean =
        role == GroupRole.OWNER || role == GroupRole.ADMIN || role == GroupRole.MODERATOR
    fun canPromoteTo(actor: GroupRole, target: GroupRole): Boolean = when (actor) {
        GroupRole.OWNER -> target != GroupRole.OWNER
        GroupRole.ADMIN -> target == GroupRole.MODERATOR || target == GroupRole.MEMBER
        else -> false
    }
}

@Serializable
enum class PostAudience {
    PUBLIC,
    FOLLOWERS,
}

@Serializable
data class PostComment(
    val id: String,
    val authorName: String,
    val authorHandle: String,
    val text: String,
    val createdAtLabel: String = "الآن",
    val createdAtMs: Long = System.currentTimeMillis(),
)

@Serializable
data class SocialStory(
    val id: String,
    val authorName: String,
    val authorHandle: String,
    val text: String,
    val bgColorHex: Long = 0xFF1E3A8AL,
    val createdAtMs: Long = System.currentTimeMillis(),
    val expiresAtMs: Long = createdAtMs + 86_400_000L,
    val viewed: Boolean = false,
)

@Serializable
data class ChatThread(
    val id: String,
    val name: String,
    val handle: String,
    val avatarColorHex: Long = 0xFF0F766EL,
    val lastMessage: String = "",
    val updatedAtLabel: String = "الآن",
    val updatedAtMs: Long = System.currentTimeMillis(),
    val unreadCount: Int = 0,
    val verified: Boolean = false,
    val muted: Boolean = false,
    val hidden: Boolean = false,
    val disappearingSeconds: Long? = null,
    val isCloud: Boolean = false,
    val draftText: String = "",
    val messages: List<ChatMessage> = emptyList(),
    val isGroup: Boolean = false,
    val groupInfo: SirajGroupInfo? = null,
)

@Serializable
data class CommunityPost(
    val id: String,
    val authorName: String,
    val authorHandle: String,
    val text: String,
    val createdAtLabel: String = "الآن",
    val createdAtMs: Long = System.currentTimeMillis(),
    val liked: Boolean = false,
    val saved: Boolean = false,
    val likesCount: Int = 0,
    val audience: PostAudience = PostAudience.PUBLIC,
    val comments: List<PostComment> = emptyList(),
)

@Serializable
data class RegisteredDevice(
    val deviceId: String,
    val deviceName: String,
    val platform: String = "android",
    val appVersion: String = "5.1.0",
    val lastSeenAtLabel: String = "الآن",
    val isCurrentDevice: Boolean = false,
)

@Serializable
data class SafetyReport(
    val id: String,
    val targetHandle: String,
    val reason: String,
    val createdAtMs: Long,
)

@Serializable
enum class CallType {
    AUDIO,
    VIDEO,
}

@Serializable
enum class CallLogStatus {
    COMPLETED,
    MISSED,
    DECLINED,
    FAILED,
}

@Serializable
data class CallLogEntry(
    val id: String,
    val peerName: String,
    val peerHandle: String,
    val conversationId: String,
    val type: CallType = CallType.AUDIO,
    val outgoing: Boolean = true,
    val status: CallLogStatus = CallLogStatus.COMPLETED,
    val durationSec: Int = 0,
    val startedAtMs: Long = System.currentTimeMillis(),
)

@Serializable
data class IceServerConfig(
    val stunUrl: String = "stun:stun.l.google.com:19302",
    val turnUrl: String = "",
    val turnUsername: String = "",
    val turnCredential: String = "",
)

@Serializable
enum class AiProviderType {
    OPENAI_COMPATIBLE,
    GEMINI,
    OLLAMA_LOCAL,
}

@Serializable
data class AiAssistantConfig(
    val enabled: Boolean = false,
    val provider: AiProviderType = AiProviderType.OPENAI_COMPATIBLE,
    val baseUrl: String = "https://api.openai.com/v1",
    val modelName: String = "gpt-4o-mini",
)

@Serializable
data class AiChatMessage(
    val id: String,
    val fromUser: Boolean,
    val text: String,
    val createdAtMs: Long = System.currentTimeMillis(),
)

@Serializable
data class SirajState(
    val schemaVersion: Int = SIRAJ_SCHEMA_VERSION,
    val profile: UserProfile = UserProfile(),
    val themeMode: AppThemeMode = AppThemeMode.DARK,
    val accentPreset: SirajAccentPreset = SirajAccentPreset.AMBER,
    val language: AppLanguage = AppLanguage.ARABIC,
    val screenshotProtectionEnabled: Boolean = true,
    val readReceipts: Boolean = true,
    val notificationsEnabled: Boolean = true,
    val chats: List<ChatThread> = emptyList(),
    val posts: List<CommunityPost> = emptyList(),
    val stories: List<SocialStory> = emptyList(),
    val followingHandles: List<String> = emptyList(),
    val callHistory: List<CallLogEntry> = emptyList(),
    val iceServerConfig: IceServerConfig = IceServerConfig(),
    val aiConfig: AiAssistantConfig = AiAssistantConfig(),
    val blockedHandles: List<String> = emptyList(),
    val reports: List<SafetyReport> = emptyList(),
)

@Serializable
data class SirajBackupStats(
    val chats: Int,
    val messages: Int,
    val posts: Int,
)

@Serializable
data class SirajBackupEnvelope(
    val format: String = "siraj-backup",
    val version: Int = SIRAJ_SCHEMA_VERSION,
    val exportedAtMs: Long,
    val stats: SirajBackupStats,
    val checksum: String,
    val data: SirajState,
)

@Serializable
data class SirajEncryptedBackupEnvelope(
    val format: String = "siraj-encrypted-backup",
    val version: Int = SIRAJ_SCHEMA_VERSION,
    val kdf: String = "PBKDF2WithHmacSHA256",
    val iterations: Int = 120_000,
    val cipher: String = "AES/GCM/NoPadding",
    val exportedAtMs: Long,
    val stats: SirajBackupStats,
    val saltBase64: String,
    val ivBase64: String,
    val ciphertextBase64: String,
)

// ---- Milestone 6: End-to-End Encryption (E2EE) Protocol Models ----

@Serializable
data class E2eeOneTimePreKeyPub(
    val id: Int,
    val publicKeyB64: String,
)

@Serializable
data class E2eePublicKeyBundle(
    val deviceId: String,
    val identityDhPubB64: String,
    val identitySignPubB64: String,
    val signedPreKeyId: Int,
    val signedPreKeyPubB64: String,
    val signedPreKeySigB64: String,
    val oneTimePreKeys: List<E2eeOneTimePreKeyPub> = emptyList(),
)

@Serializable
data class E2eePrivateIdentity(
    val deviceId: String,
    val identityDhPrivB64: String,
    val identityDhPubB64: String,
    val identitySignPrivB64: String,
    val identitySignPubB64: String,
    val signedPreKeyId: Int,
    val signedPreKeyPrivB64: String,
    val signedPreKeyPubB64: String,
    val signedPreKeySigB64: String,
    val oneTimePreKeyPrivs: Map<Int, String> = emptyMap(),
    val oneTimePreKeyPubs: Map<Int, String> = emptyMap(),
) {
    fun toPublicBundle(): E2eePublicKeyBundle = E2eePublicKeyBundle(
        deviceId = deviceId,
        identityDhPubB64 = identityDhPubB64,
        identitySignPubB64 = identitySignPubB64,
        signedPreKeyId = signedPreKeyId,
        signedPreKeyPubB64 = signedPreKeyPubB64,
        signedPreKeySigB64 = signedPreKeySigB64,
        oneTimePreKeys = oneTimePreKeyPubs.entries
            .sortedBy { it.key }
            .map { E2eeOneTimePreKeyPub(id = it.key, publicKeyB64 = it.value) },
    )
}

@Serializable
data class E2eeWireEnvelope(
    val v: Int = 1,
    val senderDeviceId: String,
    val senderIdentityDhPubB64: String,
    val ephemeralDhPubB64: String,
    val recipientSignedPreKeyId: Int,
    val recipientOneTimePreKeyId: Int? = null,
    val chainIndex: Int,
    val ciphertextB64: String,
)

data class SafetyNumberInfo(
    val peerHandle: String,
    val formatted60Digits: String,
    val groups: List<String>,
    val qrPayload: String,
    val peerVerified: Boolean,
    val keyChangedWarning: Boolean = false,
)

fun normalizeSirajHandle(raw: String): String {
    val cleaned = raw.trim().trimStart('@').lowercase().replace(Regex("[^a-z0-9._-]"), "")
    return if (cleaned.length >= 2) "@$cleaned" else ""
}

fun isValidSirajId(raw: String): Boolean {
    val clean = raw.trim().trimStart('@').lowercase()
    return Regex("^[a-z0-9][a-z0-9._-]{1,31}$").matches(clean)
}

fun isUuid(value: String): Boolean =
    Regex("^[0-9a-fA-F]{8}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{12}$")
        .matches(value)

object SirajMediaWireCodec {
    const val PREFIX = "siraj-media:v1:"
    private val json = kotlinx.serialization.json.Json { ignoreUnknownKeys = true; encodeDefaults = true }

    @Serializable
    data class WirePayload(
        val attachment: MediaAttachment,
        val caption: String = "",
    )

    fun encode(attachment: MediaAttachment, caption: String = ""): String {
        val cleanAttachment = attachment.copy(localPath = null)
        return PREFIX + json.encodeToString(WirePayload.serializer(), WirePayload(cleanAttachment, caption))
    }

    fun decode(rawBody: String): Pair<String, MediaAttachment?> {
        if (!rawBody.startsWith(PREFIX)) return rawBody to null
        return runCatching {
            val payload = json.decodeFromString(WirePayload.serializer(), rawBody.removePrefix(PREFIX))
            val fallbackLabel = when (payload.attachment.type) {
                MediaAttachmentType.IMAGE -> "📷 صورة: ${payload.attachment.fileName}"
                MediaAttachmentType.AUDIO -> "🎙️ رسالة صوتية (${payload.attachment.durationSec}ث)"
                MediaAttachmentType.VIDEO -> "🎬 فيديو: ${payload.attachment.fileName}"
                MediaAttachmentType.FILE -> "📎 ملف: ${payload.attachment.fileName}"
            }
            payload.caption.ifBlank { fallbackLabel } to payload.attachment
        }.getOrElse { rawBody to null }
    }

    fun formatBytes(bytes: Long): String {
        if (bytes <= 0L) return "0 B"
        return when {
            bytes < 1024 -> "$bytes B"
            bytes < 1024 * 1024 -> "${bytes / 1024} KB"
            else -> String.format(java.util.Locale.US, "%.1f MB", bytes / (1024.0 * 1024.0))
        }
    }
}
