package com.app.sirajmessenger.data.model

/**
 * Pure-Kotlin Flagship Helpers for Siraj v7.0:
 * - Telegram-style ||spoiler|| parser (handles unclosed delimiters safely)
 * - Chat Folder filtering (All, Unread, Groups, Muted)
 * - Magnetically-snapping Draggable PiP 4-corner clamp math
 */
data class SpoilerParseResult(
    val isSpoiler: Boolean,
    val content: String,
)

object SirajSpoilerParser {
    fun parse(raw: String): SpoilerParseResult {
        val trimmed = raw.trim()
        if (trimmed.length >= 5 && trimmed.startsWith("||") && trimmed.endsWith("||")) {
            val inner = trimmed.substring(2, trimmed.length - 2).trim()
            if (inner.isNotEmpty()) {
                return SpoilerParseResult(isSpoiler = true, content = inner)
            }
        }
        return SpoilerParseResult(isSpoiler = false, content = raw)
    }

    fun wrapAsSpoiler(raw: String): String {
        val trimmed = raw.trim()
        if (trimmed.isEmpty()) return "||نص مخفي||"
        return if (trimmed.startsWith("||") && trimmed.endsWith("||")) trimmed else "||$trimmed||"
    }
}

enum class SirajChatFolder(val id: String, val labelAr: String) {
    ALL("all", "الكل"),
    UNREAD("unread", "غير مقروءة"),
    GROUPS("groups", "المجموعات"),
    MUTED("muted", "مكتومة"),
}

object SirajChatFolderFilter {
    fun filter(
        chats: List<ChatThread>,
        folderId: String,
        blockedHandlesLower: Set<String>,
        query: String,
    ): List<ChatThread> {
        val q = query.trim().lowercase()
        return chats
            .filter { !it.hidden && it.handle.lowercase() !in blockedHandlesLower }
            .filter { chat ->
                when (folderId) {
                    SirajChatFolder.UNREAD.id -> chat.unreadCount > 0
                    SirajChatFolder.GROUPS.id -> chat.isGroup
                    SirajChatFolder.MUTED.id -> chat.muted
                    else -> true
                }
            }
            .filter { chat ->
                q.isEmpty() ||
                    chat.name.lowercase().contains(q) ||
                    chat.handle.lowercase().contains(q) ||
                    chat.lastMessage.lowercase().contains(q) ||
                    chat.draftText.lowercase().contains(q)
            }
    }
}

data class PipOffset(val x: Float, val y: Float)

object SirajPipSnapMath {
    fun clamp(
        x: Float,
        y: Float,
        containerWidth: Float,
        containerHeight: Float,
        pipWidth: Float,
        pipHeight: Float,
        marginX: Float,
        topSafeY: Float,
        bottomSafeY: Float,
    ): PipOffset {
        val maxX = (containerWidth - pipWidth - marginX).coerceAtLeast(marginX)
        val maxY = (containerHeight - pipHeight - bottomSafeY).coerceAtLeast(topSafeY)
        return PipOffset(
            x = x.coerceIn(marginX, maxX),
            y = y.coerceIn(topSafeY, maxY),
        )
    }

    fun snapToNearestCorner(
        x: Float,
        y: Float,
        containerWidth: Float,
        containerHeight: Float,
        pipWidth: Float,
        pipHeight: Float,
        marginX: Float,
        topSafeY: Float,
        bottomSafeY: Float,
    ): PipOffset {
        val maxX = (containerWidth - pipWidth - marginX).coerceAtLeast(marginX)
        val maxY = (containerHeight - pipHeight - bottomSafeY).coerceAtLeast(topSafeY)
        val midX = (marginX + maxX) / 2f
        val midY = (topSafeY + maxY) / 2f
        val targetX = if (x + pipWidth / 2f < containerWidth / 2f) marginX else maxX
        val targetY = if (y + pipHeight / 2f < (topSafeY + maxY + pipHeight) / 2f) topSafeY else maxY
        return PipOffset(
            x = targetX.coerceIn(marginX, maxX.coerceAtLeast(midX)),
            y = targetY.coerceIn(topSafeY, maxY.coerceAtLeast(midY)),
        )
    }
}
