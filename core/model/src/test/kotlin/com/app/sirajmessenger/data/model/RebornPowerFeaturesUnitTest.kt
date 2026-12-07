package com.app.sirajmessenger.data.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class RebornPowerFeaturesUnitTest {

    @Test
    fun viewOnceStickerLocationAndContactRoundTrip() {
        val vo = RebornWireCodec.encodeViewOnce("رمز الدخول السري 9481")
        val parsedVo = RebornWireCodec.parse(vo)
        assertTrue(parsedVo is ParsedRebornMessage.ViewOnce)
        assertEquals("رمز الدخول السري 9481", (parsedVo as ParsedRebornMessage.ViewOnce).secretText)
        assertEquals("1️⃣ رسالة بإخفاء محلي", RebornWireCodec.formatPreview(vo))

        val st = RebornWireCodec.encodeSticker("vibes", "🚀", "انطلقنا للقمة!")
        val parsedSt = RebornWireCodec.parse(st) as ParsedRebornMessage.Sticker
        assertEquals("vibes", parsedSt.packId)
        assertEquals("🚀", parsedSt.glyph)
        assertEquals("انطلقنا للقمة!", parsedSt.title)

        val loc = RebornWireCodec.encodeLocation("الرياض — المقهى", 24.7136, 46.6753)
        val parsedLoc = RebornWireCodec.parse(loc) as ParsedRebornMessage.LocationPin
        assertEquals("الرياض — المقهى", parsedLoc.label)
        assertEquals(24.7136, parsedLoc.lat, 0.001)
        assertEquals(46.6753, parsedLoc.lng, 0.001)

        val contact = RebornWireCodec.encodeContactCard("أحمد سراج", "ahmad_dev")
        val parsedContact = RebornWireCodec.parse(contact) as ParsedRebornMessage.ContactCard
        assertEquals("أحمد سراج", parsedContact.displayName)
        assertEquals("@ahmad_dev", parsedContact.handle)
    }

    @Test
    fun analyticsAndOfflineCatchUpComputeAccurateStats() {
        val msgs = listOf(
            ChatMessage(id = "1", fromMe = true, text = "مرحباً! شوف الرابط https://github.com/Moryjin/siraj-reborn", createdAtLabel = "10:00", reactions = listOf("🔥")),
            ChatMessage(id = "2", fromMe = false, text = "ممتاز جداً! متى نطلق النسخة الجديدة؟", createdAtLabel = "10:02", reactions = listOf("🔥", "👍")),
            ChatMessage(id = "3", fromMe = true, text = RebornWireCodec.encodePoll("p1", "الموعد؟", listOf("اليوم", "غداً")), createdAtLabel = "10:03"),
            ChatMessage(id = "4", fromMe = false, text = RebornWireCodec.encodePollVote("p1", 0, "اليوم"), createdAtLabel = "10:04"),
            ChatMessage(
                id = "5",
                fromMe = false,
                text = "رسالة صوتية",
                createdAtLabel = "10:05",
                attachment = MediaAttachment(type = MediaAttachmentType.AUDIO, fileName = "voice.m4a", mimeType = "audio/mp4", durationSec = 12),
            ),
        )

        val insights = RebornAnalyticsEngine.computeChatInsights(msgs)
        assertEquals(4, insights.totalMessages) // PollVote excluded from raw count
        assertEquals(2, insights.myMessages)
        assertEquals(2, insights.peerMessages)
        assertEquals(1, insights.voiceCount)
        assertEquals(1, insights.pollCount)
        assertEquals(1, insights.linkCount)
        assertEquals("🔥", insights.topEmoji)

        val summary = RebornAnalyticsEngine.buildOfflineCatchUp(msgs)
        assertEquals(4, summary.messageCountAnalyzed)
        assertEquals(1, summary.extractedLinks.size)
        assertEquals("https://github.com/Moryjin/siraj-reborn", summary.extractedLinks.first())
        assertEquals(1, summary.activePollsCount)
        assertEquals(1, summary.openQuestions.size)
    }

    @Test
    fun stickerPacksAndQuickRepliesArePopulated() {
        val totalStickers = RebornPowerCatalog.stickerPacks.sumOf { it.stickers.size }
        assertEquals(24, totalStickers)
        assertTrue(RebornPowerCatalog.defaultQuickReplies.size >= 6)
    }

    @Test
    fun chatStreakAndSpoilerHelpersWorkAccurately() {
        val dayMs = 86_400_000L
        val base = 20_000L * dayMs
        val msgs = listOf(
            ChatMessage(id = "a", fromMe = true, text = "يوم 1", createdAtLabel = "10:00", createdAtMs = base),
            ChatMessage(id = "b", fromMe = false, text = "يوم 2", createdAtLabel = "10:00", createdAtMs = base + dayMs),
            ChatMessage(id = "c", fromMe = true, text = "يوم 3", createdAtLabel = "10:00", createdAtMs = base + 2 * dayMs),
            ChatMessage(id = "d", fromMe = true, text = "قديم جداً", createdAtLabel = "10:00", createdAtMs = base - 5 * dayMs),
        )
        assertEquals(3, RebornAnalyticsEngine.computeChatStreakDays(msgs))
        assertEquals(0, RebornAnalyticsEngine.computeChatStreakDays(emptyList()))

        val sp = SirajSpoilerParser.parse("||هدية ريبورن||")
        assertTrue(sp.isSpoiler)
        assertEquals("هدية ريبورن", sp.content)
    }
}
