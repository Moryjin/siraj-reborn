package com.app.sirajmessenger.data.model

import kotlinx.serialization.Serializable
import java.util.Calendar

@Serializable
data class ScheduledMessage(
    val id: String,
    val chatId: String,
    val chatName: String,
    val text: String,
    val effect: RebornMessageEffect = RebornMessageEffect.NONE,
    val scheduledForMs: Long,
    val createdAtMs: Long = System.currentTimeMillis(),
)

@Serializable
data class MessageReminder(
    val id: String,
    val chatId: String,
    val chatName: String,
    val messageId: String,
    val previewText: String,
    val remindAtMs: Long,
    val dismissed: Boolean = false,
)

@Serializable
data class QuickReplyTemplate(
    val id: String,
    val shortcut: String,
    val text: String,
)

data class RebornSticker(
    val packId: String,
    val glyph: String,
    val title: String,
    val accentHex: Long,
)

data class RebornStickerPack(
    val id: String,
    val titleAr: String,
    val stickers: List<RebornSticker>,
)

data class ChatInsightsSummary(
    val totalMessages: Int,
    val myMessages: Int,
    val peerMessages: Int,
    val totalWords: Int,
    val voiceCount: Int,
    val imageCount: Int,
    val fileCount: Int,
    val pollCount: Int,
    val linkCount: Int,
    val topEmoji: String?,
    val peakHourLabel: String,
)

data class ChatCatchUpSummary(
    val messageCountAnalyzed: Int,
    val bulletHighlights: List<String>,
    val extractedLinks: List<String>,
    val activePollsCount: Int,
    val openQuestions: List<String>,
)

object RebornPowerCatalog {
    val defaultQuickReplies: List<QuickReplyTemplate> = listOf(
        QuickReplyTemplate("qr_1", "/طريق", "أنا في الطريق الآن، أصل خلال دقائق 🚗"),
        QuickReplyTemplate("qr_2", "/مشغول", "مشغول حالياً، سأعود للرد عليك فور ما أتفرغ ⚡"),
        QuickReplyTemplate("qr_3", "/تم", "تم الاستلام والمراجعة بنجاح ✅"),
        QuickReplyTemplate("qr_4", "/مكالمة", "هل أنت متاح لمكالمة سريعة الآن؟ 📞"),
        QuickReplyTemplate("qr_5", "/شكراً", "شكراً جزيلاً، أقدّر مجهودك كثيراً 🌟"),
        QuickReplyTemplate("qr_6", "/موعد", "ممتاز، نؤكد موعدنا كما اتفقنا تماماً 🤝"),
    )

    val stickerPacks: List<RebornStickerPack> = listOf(
        RebornStickerPack(
            id = "greetings",
            titleAr = "تحيات ومجاملات",
            stickers = listOf(
                RebornSticker("greetings", "👋", "أهلاً وسهلاً!", 0xFF0084FFL),
                RebornSticker("greetings", "☀️", "صباح النور والسرور", 0xFFF59E0BL),
                RebornSticker("greetings", "🌙", "مساء الخير والهدوء", 0xFF7C3AEDL),
                RebornSticker("greetings", "🤲", "جزاك الله خيراً", 0xFF10B981L),
                RebornSticker("greetings", "💐", "تسلم يدك!", 0xFFEC4899L),
                RebornSticker("greetings", "🤝", "على راسي والله", 0xFF06B6D4L),
                RebornSticker("greetings", "✨", "منوّر الدردشة", 0xFFA855F7L),
                RebornSticker("greetings", "☕", "قهوة وسواليف؟", 0xFFD97706L),
            ),
        ),
        RebornStickerPack(
            id = "vibes",
            titleAr = "حماس وتفاعل",
            stickers = listOf(
                RebornSticker("vibes", "🔥", "شغل نار!", 0xFFF43F5EL),
                RebornSticker("vibes", "🚀", "انطلقنا للقمة!", 0xFF0084FFL),
                RebornSticker("vibes", "🎉", "ألف مبروك!", 0xFFEC4899L),
                RebornSticker("vibes", "👑", "أسطورة بكل معنى الكلمة", 0xFFF59E0BL),
                RebornSticker("vibes", "😂", "متت ضحك والله!", 0xFF06B6D4L),
                RebornSticker("vibes", "🤯", "فكرة عبقرية!", 0xFF7C3AEDL),
                RebornSticker("vibes", "💯", "أتفق معك 100%", 0xFF10B981L),
                RebornSticker("vibes", "👀", "أراقب بصمت...", 0xFF64748BL),
            ),
        ),
        RebornStickerPack(
            id = "work",
            titleAr = "عمل وبرمجة",
            stickers = listOf(
                RebornSticker("work", "💻", "غارق في الكود", 0xFF0084FFL),
                RebornSticker("work", "✅", "المهمة أُنجزت بنجاح", 0xFF10B981L),
                RebornSticker("work", "🧠", "جارٍ التفكير العميق", 0xFF7C3AEDL),
                RebornSticker("work", "📌", "ثبّت هذه النقطة!", 0xFFF59E0BL),
                RebornSticker("work", "⚡", "تحديث سريع وصل", 0xFF06B6D4L),
                RebornSticker("work", "🛡️", "النظام مؤمّن بالكامل", 0xFF059669L),
                RebornSticker("work", "🛠️", "جارٍ إصلاح الخلل", 0xFFF43F5EL),
                RebornSticker("work", "🎯", "في الصميم تماماً", 0xFFEC4899L),
            ),
        ),
    )

    val quickLocationPresets: List<Triple<String, Double, Double>> = listOf(
        Triple("موقعي الحالي (الرياض)", 24.7136, 46.6753),
        Triple("وسط المدينة (تونس)", 36.8065, 10.1815),
        Triple("مقهى اللقاء (دبي)", 25.2048, 55.2708),
        Triple("القاهرة — وسط البلد", 30.0444, 31.2357),
    )
}

object RebornAnalyticsEngine {
    private val URL_REGEX = Regex("""https?://[^\s<>"]+""", RegexOption.IGNORE_CASE)

    fun extractUrls(messages: List<ChatMessage>): List<String> {
        val found = LinkedHashSet<String>()
        messages.forEach { msg ->
            URL_REGEX.findAll(msg.text).forEach { m ->
                found.add(m.value.trimEnd('.', ',', ')', ']', '؛', '،'))
            }
        }
        return found.toList()
    }

    fun computeChatInsights(messages: List<ChatMessage>): ChatInsightsSummary {
        val realMsgs = messages.filterNot { RebornWireCodec.parse(it.text) is ParsedRebornMessage.PollVote }
        val total = realMsgs.size
        val mine = realMsgs.count { it.fromMe }
        val peer = total - mine
        val words = realMsgs.sumOf { msg ->
            RebornWireCodec.formatPreview(msg.text)
                .split(Regex("\\s+"))
                .count { it.isNotBlank() }
        }
        val voice = realMsgs.count { it.attachment?.type == MediaAttachmentType.AUDIO }
        val images = realMsgs.count { it.attachment?.type == MediaAttachmentType.IMAGE }
        val files = realMsgs.count {
            val t = it.attachment?.type
            t == MediaAttachmentType.FILE || t == MediaAttachmentType.VIDEO
        }
        val polls = realMsgs.count { RebornWireCodec.parse(it.text) is ParsedRebornMessage.Poll }
        val links = extractUrls(realMsgs).size

        // Most-used reaction / giant emoji
        val emojiCounts = HashMap<String, Int>()
        realMsgs.forEach { msg ->
            msg.reactions.forEach { r -> emojiCounts[r] = (emojiCounts[r] ?: 0) + 1 }
            val parsed = RebornWireCodec.parse(msg.text)
            if (parsed is ParsedRebornMessage.GiantReaction) {
                emojiCounts[parsed.emoji] = (emojiCounts[parsed.emoji] ?: 0) + 1
            }
        }
        val topEmoji = emojiCounts.maxByOrNull { it.value }?.key

        // Peak hour bucket
        val hourCounts = IntArray(24)
        val cal = Calendar.getInstance()
        realMsgs.forEach { msg ->
            cal.timeInMillis = msg.createdAtMs
            hourCounts[cal.get(Calendar.HOUR_OF_DAY)]++
        }
        val peakHour = hourCounts.indices.maxByOrNull { hourCounts[it] } ?: 20
        val peakLabel = if (total == 0) "—" else String.format(java.util.Locale.US, "%02d:00", peakHour)

        return ChatInsightsSummary(
            totalMessages = total,
            myMessages = mine,
            peerMessages = peer,
            totalWords = words,
            voiceCount = voice,
            imageCount = images,
            fileCount = files,
            pollCount = polls,
            linkCount = links,
            topEmoji = topEmoji,
            peakHourLabel = peakLabel,
        )
    }

    /**
     * 100% offline smart Arabic conversation catch-up summary (zero API key required!).
     */
    fun buildOfflineCatchUp(messages: List<ChatMessage>, maxRecent: Int = 25): ChatCatchUpSummary {
        val recent = messages
            .filterNot { RebornWireCodec.parse(it.text) is ParsedRebornMessage.PollVote }
            .takeLast(maxRecent)

        val links = extractUrls(recent)
        val polls = recent.count { RebornWireCodec.parse(it.text) is ParsedRebornMessage.Poll }
        val questions = recent
            .filterNot { RebornWireCodec.parse(it.text) is ParsedRebornMessage.Poll }
            .map { RebornWireCodec.formatPreview(it.text).trim() }
            .filter { (it.contains("؟") || it.contains("?")) && it.length >= 6 }
            .takeLast(3)

        val highlights = mutableListOf<String>()
        val pinned = recent.filter { it.pinned }.takeLast(2)
        pinned.forEach { highlights.add("📌 مثبّت: ${RebornWireCodec.formatPreview(it.text).take(90)}") }

        val substantive = recent
            .filter { !it.pinned }
            .map { (if (it.fromMe) "أنت: " else "الطرف الآخر: ") + RebornWireCodec.formatPreview(it.text) }
            .filter { it.length >= 14 }
            .takeLast(4)
        highlights.addAll(substantive.map { it.take(100) })

        if (highlights.isEmpty() && recent.isNotEmpty()) {
            highlights.add("آخر رسالة: ${RebornWireCodec.formatPreview(recent.last().text).take(90)}")
        }

        return ChatCatchUpSummary(
            messageCountAnalyzed = recent.size,
            bulletHighlights = highlights.take(5),
            extractedLinks = links.take(5),
            activePollsCount = polls,
            openQuestions = questions,
        )
    }

    /**
     * Computes consecutive daily messaging streak (days with >=1 message ending on latest active day).
     */
    fun computeChatStreakDays(messages: List<ChatMessage>): Int {
        val dayIndices = messages
            .filter { it.createdAtMs > 0L }
            .map { it.createdAtMs / 86_400_000L }
            .distinct()
            .sortedDescending()
        if (dayIndices.isEmpty()) return 0
        var streak = 1
        for (i in 0 until dayIndices.lastIndex) {
            if (dayIndices[i] - dayIndices[i + 1] == 1L) {
                streak += 1
            } else {
                break
            }
        }
        return streak
    }
}
