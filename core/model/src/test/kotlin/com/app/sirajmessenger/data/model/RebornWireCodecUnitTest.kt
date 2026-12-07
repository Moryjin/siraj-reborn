package com.app.sirajmessenger.data.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class RebornWireCodecUnitTest {

    @Test
    fun giftWrapAndSpoilerRoundTripWithReadableLegacyFallback() {
        val giftWire = RebornWireCodec.encodeEffect("مفاجأة رائعة لك!", RebornMessageEffect.GIFT_WRAP)
        assertTrue(giftWire.contains("🎁"))
        val parsedGift = RebornWireCodec.parse(giftWire)
        assertTrue(parsedGift is ParsedRebornMessage.Effect)
        val eff = parsedGift as ParsedRebornMessage.Effect
        assertEquals(RebornMessageEffect.GIFT_WRAP, eff.effect)
        assertEquals("مفاجأة رائعة لك!", eff.text)
        assertFalse(eff.isVanish)

        val spoilerVanish = RebornWireCodec.encodeEffect("كلمة سر مؤقتة", RebornMessageEffect.SPOILER, vanish = true)
        assertTrue(RebornWireCodec.isVanishMessage(spoilerVanish))
        val parsedVanish = RebornWireCodec.parse(spoilerVanish) as ParsedRebornMessage.Effect
        assertEquals(RebornMessageEffect.SPOILER, parsedVanish.effect)
        assertTrue(parsedVanish.isVanish)
        assertEquals("كلمة سر مؤقتة", parsedVanish.text)
    }

    @Test
    fun pollEncodeDecodeAndVoteDeduplication() {
        val wire = RebornWireCodec.encodePoll(
            pollId = "lunch42",
            question = "أين نلتقي اليوم؟",
            options = listOf("المقهى", "المكتبة", "أونلاين"),
        )
        val parsed = RebornWireCodec.parse(wire)
        assertTrue(parsed is ParsedRebornMessage.Poll)
        val poll = (parsed as ParsedRebornMessage.Poll).poll
        assertEquals("lunch42", poll.pollId)
        assertEquals(3, poll.options.size)

        val msgs = listOf(
            ChatMessage(id = "m1", fromMe = true, text = wire, createdAtLabel = "الآن"),
            ChatMessage(id = "m2", fromMe = true, text = RebornWireCodec.encodePollVote("lunch42", 0, "المقهى"), createdAtLabel = "الآن"),
            // User changes vote from 0 -> 2; latest vote must replace earlier vote
            ChatMessage(id = "m3", fromMe = true, text = RebornWireCodec.encodePollVote("lunch42", 2, "أونلاين"), createdAtLabel = "الآن"),
            ChatMessage(id = "m4", fromMe = false, text = RebornWireCodec.encodePollVote("lunch42", 2, "أونلاين"), createdAtLabel = "الآن"),
        )
        val tally = RebornWireCodec.computePollTally(msgs, poll)
        assertEquals(2, tally.totalVotes)
        assertEquals(listOf(0, 0, 2), tally.countsByOption)
        assertEquals(2, tally.myVotedIndex)
    }

    @Test
    fun giantReactionAndPreviewFormatting() {
        val giant = RebornWireCodec.encodeGiantReaction("🔥")
        val parsed = RebornWireCodec.parse(giant)
        assertTrue(parsed is ParsedRebornMessage.GiantReaction)
        assertEquals("🔥", (parsed as ParsedRebornMessage.GiantReaction).emoji)
        assertEquals("🔥", RebornWireCodec.formatPreview(giant))
        assertEquals("👻 رسالة بإخفاء محلي", RebornWireCodec.formatPreview(RebornWireCodec.encodeVanish("سر")))
    }

    @Test
    fun chatThemeCatalogHasEightDistinctThemes() {
        assertEquals(8, RebornChatTheme.entries.size)
        assertEquals(8, RebornChatTheme.entries.map { it.id }.toSet().size)
    }
}
