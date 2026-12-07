package com.app.sirajmessenger.core.database

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(tableName = "conversations")
data class ConversationEntity(
    @PrimaryKey val id: String,
    val name: String,
    val handle: String,
    val avatarColorHex: Long,
    val lastMessage: String,
    val updatedAtLabel: String,
    val updatedAtMs: Long,
    val unreadCount: Int,
    val verified: Boolean,
    val muted: Boolean,
    val hidden: Boolean,
    val disappearingSeconds: Long?,
    val isCloud: Boolean,
    val draftText: String,
    val isGroup: Boolean = false,
    val groupInfoJson: String? = null,
)

@Entity(
    tableName = "messages",
    foreignKeys = [
        ForeignKey(
            entity = ConversationEntity::class,
            parentColumns = ["id"],
            childColumns = ["conversationId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [
        Index(value = ["conversationId", "createdAtMs"]),
    ],
)
data class MessageEntity(
    @PrimaryKey val id: String,
    val conversationId: String,
    val fromMe: Boolean,
    val text: String,
    val createdAtLabel: String,
    val createdAtMs: Long,
    val replyToId: String?,
    val replyToText: String?,
    val replyToFromMe: Boolean?,
    val reactionsJson: String,
    val saved: Boolean,
    val pinned: Boolean,
    val expiresAtMs: Long?,
    val deliveryStatus: String,
    val editedAtMs: Long?,
    val clientMsgId: String?,
    val attachmentJson: String? = null,
)

@Entity(
    tableName = "outbox_queue",
    indices = [Index(value = ["conversationId", "createdAtMs"])],
)
data class OutboxMessageEntity(
    @PrimaryKey val clientMsgId: String,
    val conversationId: String,
    val body: String,
    val replyToId: String?,
    val attemptCount: Int,
    val createdAtMs: Long,
    val lastError: String?,
)

@Entity(tableName = "community_posts")
data class CommunityPostEntity(
    @PrimaryKey val id: String,
    val authorName: String,
    val authorHandle: String,
    val text: String,
    val createdAtLabel: String,
    val createdAtMs: Long,
    val liked: Boolean,
    val saved: Boolean,
    val likesCount: Int,
    val audience: String = "PUBLIC",
    val commentsJson: String = "[]",
)

@Entity(tableName = "blocked_handles")
data class BlockedHandleEntity(
    @PrimaryKey val handle: String,
    val blockedAtMs: Long,
)

@Entity(tableName = "safety_reports")
data class SafetyReportEntity(
    @PrimaryKey val id: String,
    val targetHandle: String,
    val reason: String,
    val createdAtMs: Long,
)
