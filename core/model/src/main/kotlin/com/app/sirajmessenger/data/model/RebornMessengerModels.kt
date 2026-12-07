package com.app.sirajmessenger.data.model

import kotlinx.serialization.Serializable

@Serializable
enum class RebornChatTheme(
    val id: String,
    val labelAr: String,
    val labelEn: String,
    val startColorHex: Long,
    val endColorHex: Long,
    val accentHex: Long,
) {
    ELECTRIC_COBALT("cobalt", "النبض الأزرق", "Electric Cobalt", 0xFF0084FFL, 0xFF5B4BFFL, 0xFF0084FFL),
    AURORA_VIOLET("aurora", "أورورا بنفسجية", "Aurora Violet", 0xFF7C3AEDL, 0xFFEC4899L, 0xFFA855F7L),
    SUNSET_ROSE("sunset", "غروب وردي", "Sunset Rose", 0xFFF43F5EL, 0xFFFB923CL, 0xFFF43F5EL),
    EMERALD_GLASS("emerald", "زمرد زجاجي", "Emerald Glass", 0xFF059669L, 0xFF06B6D4L, 0xFF10B981L),
    OBSIDIAN_GOLD("gold", "عنبر ملكي", "Royal Amber", 0xFFD97706L, 0xFFF59E0BL, 0xFFF59E0BL),
    CYBER_CYAN("cyan", "سماوي مشرق", "Cyber Cyan", 0xFF0284C7L, 0xFF22D3EEL, 0xFF06B6D4L),
    CRIMSON_VELVET("crimson", "مخمل قرمزي", "Crimson Velvet", 0xFFBE123CL, 0xFF9333EAL, 0xFFE11D48L),
    MONOCHROME_INK("mono", "حبر كلاسيكي", "Classic Ink", 0xFF334155L, 0xFF1E293BL, 0xFF64748BL),
}

@Serializable
enum class RebornMessageEffect(val tag: String, val labelAr: String, val labelEn: String) {
    NONE("", "عادي", "Normal"),
    GIFT_WRAP("🎁 [هدية]", "تغليف هدية", "Gift Wrap"),
    SPOILER("🕶️ [مموّه]", "رسالة مموّهة", "Spoiler Blur"),
    FIRE("🔥 [نار]", "تأثير نار", "Fire Burst"),
    HEARTS("❤️ [قلوب]", "تأثير قلوب", "Floating Hearts"),
    CONFETTI("🎉 [احتفال]", "احتفال", "Confetti"),
}

@Serializable
data class RebornChatCustomization(
    val chatId: String,
    val theme: RebornChatTheme = RebornChatTheme.ELECTRIC_COBALT,
    val nickname: String = "",
    val quickReactionEmoji: String = "👍",
    val vanishModeEnabled: Boolean = false,
    val pinnedChat: Boolean = false,
    val archivedChat: Boolean = false,
)

@Serializable
data class RebornBubbleNote(
    val id: String,
    val authorName: String,
    val authorHandle: String,
    val text: String,
    val moodEmoji: String = "⚡",
    val createdAtMs: Long = System.currentTimeMillis(),
    val expiresAtMs: Long = createdAtMs + 86_400_000L,
)

@Serializable
data class RebornPollData(
    val pollId: String,
    val question: String,
    val options: List<String>,
)

@Serializable
data class RebornPollVote(
    val pollId: String,
    val optionIndex: Int,
    val label: String,
    val voterHandle: String = "",
)

data class RebornPollTally(
    val poll: RebornPollData,
    val countsByOption: List<Int>,
    val totalVotes: Int,
    val myVotedIndex: Int?,
)

sealed class ParsedRebornMessage {
    data class Plain(val text: String) : ParsedRebornMessage()
    data class Effect(val effect: RebornMessageEffect, val text: String, val isVanish: Boolean = false) : ParsedRebornMessage()
    data class Vanish(val text: String) : ParsedRebornMessage()
    data class GiantReaction(val emoji: String) : ParsedRebornMessage()
    data class Poll(val poll: RebornPollData) : ParsedRebornMessage()
    data class PollVote(val vote: RebornPollVote) : ParsedRebornMessage()
    data class ViewOnce(val secretText: String) : ParsedRebornMessage()
    data class Sticker(val packId: String, val glyph: String, val title: String) : ParsedRebornMessage()
    data class LocationPin(val label: String, val lat: Double, val lng: Double) : ParsedRebornMessage()
    data class ContactCard(val displayName: String, val handle: String) : ParsedRebornMessage()
}

/**
 * 100% backward-compatible wire codec between Siraj v6.1.0 and Siraj Reborn.
 * Legacy Siraj v6.1.0 clients display every encoded message cleanly as human-readable Arabic text,
 * while Siraj Reborn upgrades them into interactive Messenger widgets (Gift Wrap, Spoiler, Vanish, Polls, Giant Emoji).
 */
object RebornWireCodec {
    /** Additive wire format version for future backward-compatible extensions. */
    const val WIRE_VERSION: Int = 1
    private val VERSION_TAG_REGEX = Regex("""^\[v(\d+)]\s+(.+)$""")
    private const val VANISH_PREFIX = "👻 [متلاشية] "
    private const val GIANT_PREFIX = "⚡ [تفاعل] "
    private const val VIEW_ONCE_PREFIX = "1️⃣ [مرة واحدة] "
    private val POLL_REGEX = Regex("""^📊 \[استطلاع\|([A-Za-z0-9_-]{1,40})\]\s+(.+?)\s+\|\|\s+(.+)$""")
    private val VOTE_REGEX = Regex("""^🗳️ \[تصويت\|([A-Za-z0-9_-]{1,40})\|(\d+)(?:\|(@?[A-Za-z0-9_.-]{2,32}))?\]\s*(.*)$""")
    private val STICKER_REGEX = Regex("""^🎨 \[ملصق\|([A-Za-z0-9_-]{2,24})\]\s+(.+?)\s+—\s+(.+)$""")
    private val LOCATION_REGEX = Regex("""^📍 \[موقع\]\s+(.+?)\s+\|\s*(-?\d+(?:\.\d+)?)\s*,\s*(-?\d+(?:\.\d+)?)$""")
    private val CONTACT_REGEX = Regex("""^👤 \[بطاقة صديق\]\s+(.+?)\s+\|\s+(@?[A-Za-z0-9_.-]{2,40})$""")

    /** Returns the additive wire version tag (defaults to 1 for legacy unversioned payloads). */
    fun parseVersion(rawText: String): Int {
        val m = VERSION_TAG_REGEX.matchEntire(rawText.trim()) ?: return WIRE_VERSION
        return m.groupValues[1].toIntOrNull()?.coerceAtLeast(1) ?: WIRE_VERSION
    }

    fun encodeViewOnce(secretText: String): String = "$VIEW_ONCE_PREFIX${secretText.trim()}"

    fun encodeSticker(packId: String, glyph: String, title: String): String =
        "🎨 [ملصق|${packId.trim()}] ${glyph.trim()} — ${title.trim()}"

    fun encodeLocation(label: String, lat: Double, lng: Double): String {
        val cleanLabel = label.trim().replace("|", " ").ifBlank { "موقع مشترك" }
        val latStr = String.format(java.util.Locale.US, "%.5f", lat)
        val lngStr = String.format(java.util.Locale.US, "%.5f", lng)
        return "📍 [موقع] $cleanLabel | $latStr,$lngStr"
    }

    fun encodeContactCard(displayName: String, handle: String): String {
        val cleanName = displayName.trim().replace("|", " ").ifBlank { "صديق سراج" }
        val cleanHandle = normalizeSirajHandle(handle)
        return "👤 [بطاقة صديق] $cleanName | $cleanHandle"
    }

    fun encodeEffect(text: String, effect: RebornMessageEffect, vanish: Boolean = false): String {
        val clean = text.trim()
        val withEffect = when (effect) {
            RebornMessageEffect.NONE -> clean
            else -> "${effect.tag} $clean"
        }
        return if (vanish) "$VANISH_PREFIX$withEffect" else withEffect
    }

    fun encodeVanish(text: String): String = "$VANISH_PREFIX${text.trim()}"

    fun encodeGiantReaction(emoji: String): String = "$GIANT_PREFIX${emoji.trim().ifBlank { "👍" }}"

    fun encodePoll(pollId: String, question: String, options: List<String>): String {
        val cleanId = pollId.replace(Regex("[^A-Za-z0-9_-]"), "").take(32).ifBlank { "poll" }
        val cleanQ = question.trim().replace("||", " ").replace("\n", " ")
        val cleanOpts = options.map { it.trim().replace("|", " ").replace("\n", " ") }.filter { it.isNotBlank() }.take(5)
        return "📊 [استطلاع|$cleanId] $cleanQ || ${cleanOpts.joinToString(" | ")}"
    }

    fun encodePollVote(
        pollId: String,
        optionIndex: Int,
        optionLabel: String,
        voterHandle: String = "",
    ): String {
        val cleanId = pollId.replace(Regex("[^A-Za-z0-9_-]"), "").take(32)
        val cleanVoter = normalizeSirajHandle(voterHandle)
        val header = if (cleanVoter.isNotBlank()) {
            "🗳️ [تصويت|$cleanId|$optionIndex|$cleanVoter]"
        } else {
            "🗳️ [تصويت|$cleanId|$optionIndex]"
        }
        return "$header صوتت لـ: ${optionLabel.trim()}"
    }

    fun parse(rawText: String): ParsedRebornMessage {
        val stripped = rawText.trim()
        if (stripped.isEmpty()) return ParsedRebornMessage.Plain("")
        val trimmed = VERSION_TAG_REGEX.matchEntire(stripped)?.groupValues?.get(2)?.trim() ?: stripped

        POLL_REGEX.matchEntire(trimmed)?.let { m ->
            val opts = m.groupValues[3].split("|").map { it.trim() }.filter { it.isNotBlank() }
            if (opts.size >= 2) {
                return ParsedRebornMessage.Poll(
                    RebornPollData(
                        pollId = m.groupValues[1],
                        question = m.groupValues[2].trim(),
                        options = opts,
                    ),
                )
            }
        }

        VOTE_REGEX.matchEntire(trimmed)?.let { m ->
            val idx = m.groupValues[2].toIntOrNull()
            if (idx != null && idx >= 0) {
                return ParsedRebornMessage.PollVote(
                    RebornPollVote(
                        pollId = m.groupValues[1],
                        optionIndex = idx,
                        label = m.groupValues[4].trim(),
                        voterHandle = normalizeSirajHandle(m.groupValues[3]),
                    ),
                )
            }
        }

        if (trimmed.startsWith(VIEW_ONCE_PREFIX)) {
            return ParsedRebornMessage.ViewOnce(trimmed.removePrefix(VIEW_ONCE_PREFIX).trim())
        }

        STICKER_REGEX.matchEntire(trimmed)?.let { m ->
            return ParsedRebornMessage.Sticker(
                packId = m.groupValues[1],
                glyph = m.groupValues[2].trim(),
                title = m.groupValues[3].trim(),
            )
        }

        LOCATION_REGEX.matchEntire(trimmed)?.let { m ->
            val lat = m.groupValues[2].toDoubleOrNull()
            val lng = m.groupValues[3].toDoubleOrNull()
            if (lat != null && lng != null) {
                return ParsedRebornMessage.LocationPin(
                    label = m.groupValues[1].trim(),
                    lat = lat,
                    lng = lng,
                )
            }
        }

        CONTACT_REGEX.matchEntire(trimmed)?.let { m ->
            return ParsedRebornMessage.ContactCard(
                displayName = m.groupValues[1].trim(),
                handle = normalizeSirajHandle(m.groupValues[2]),
            )
        }

        if (trimmed.startsWith(GIANT_PREFIX)) {
            val emoji = trimmed.removePrefix(GIANT_PREFIX).trim().ifBlank { "👍" }
            return ParsedRebornMessage.GiantReaction(emoji)
        }

        val isVanish = trimmed.startsWith(VANISH_PREFIX)
        val body = if (isVanish) trimmed.removePrefix(VANISH_PREFIX).trim() else trimmed

        for (effect in RebornMessageEffect.entries) {
            if (effect == RebornMessageEffect.NONE) continue
            val prefix = "${effect.tag} "
            if (body.startsWith(prefix)) {
                return ParsedRebornMessage.Effect(
                    effect = effect,
                    text = body.removePrefix(prefix).trim(),
                    isVanish = isVanish,
                )
            }
        }

        return if (isVanish) ParsedRebornMessage.Vanish(body) else ParsedRebornMessage.Plain(body)
    }

    fun isVanishMessage(rawText: String): Boolean = rawText.trim().startsWith(VANISH_PREFIX)

    fun computePollTally(
        messages: List<ChatMessage>,
        poll: RebornPollData,
    ): RebornPollTally {
        // H-04 fix: Deduplicate by true voter identity (me vs embedded voterHandle vs legacy msg id)
        // so group polls accurately count more than two participants.
        val votesByVoter = linkedMapOf<String, Int>()
        messages.forEach { msg ->
            val parsed = parse(msg.text)
            if (parsed is ParsedRebornMessage.PollVote && parsed.vote.pollId == poll.pollId) {
                val idx = parsed.vote.optionIndex
                if (idx in poll.options.indices) {
                    val voterKey = when {
                        msg.fromMe -> "__me__"
                        parsed.vote.voterHandle.isNotBlank() -> "peer:${parsed.vote.voterHandle}"
                        else -> "legacy:${msg.id}"
                    }
                    votesByVoter[voterKey] = idx
                }
            }
        }
        val counts = MutableList(poll.options.size) { 0 }
        votesByVoter.values.forEach { idx ->
            if (idx in counts.indices) counts[idx] = counts[idx] + 1
        }
        return RebornPollTally(
            poll = poll,
            countsByOption = counts,
            totalVotes = votesByVoter.size,
            myVotedIndex = votesByVoter["__me__"],
        )
    }

    fun formatPreview(rawText: String): String {
        return when (val parsed = parse(rawText)) {
            is ParsedRebornMessage.Plain -> parsed.text
            is ParsedRebornMessage.Vanish -> "👻 رسالة بإخفاء محلي"
            is ParsedRebornMessage.GiantReaction -> parsed.emoji
            is ParsedRebornMessage.Poll -> "📊 استطلاع: ${parsed.poll.question}"
            is ParsedRebornMessage.PollVote -> "🗳️ ${parsed.vote.label.ifBlank { "تم التصويت في الاستطلاع" }}"
            is ParsedRebornMessage.ViewOnce -> "1️⃣ رسالة بإخفاء محلي"
            is ParsedRebornMessage.Sticker -> "${parsed.glyph} ملصق: ${parsed.title}"
            is ParsedRebornMessage.LocationPin -> "📍 موقع: ${parsed.label}"
            is ParsedRebornMessage.ContactCard -> "👤 بطاقة صديق: ${parsed.displayName}"
            is ParsedRebornMessage.Effect -> when (parsed.effect) {
                RebornMessageEffect.GIFT_WRAP -> "🎁 أرسل لك رسالة هدية — اضغط لفتحها"
                RebornMessageEffect.SPOILER -> "🕶️ رسالة مموّهة — اضغط للكشف"
                RebornMessageEffect.FIRE -> "🔥 ${parsed.text}"
                RebornMessageEffect.HEARTS -> "❤️ ${parsed.text}"
                RebornMessageEffect.CONFETTI -> "🎉 ${parsed.text}"
                RebornMessageEffect.NONE -> parsed.text
            }
        }
    }
}
