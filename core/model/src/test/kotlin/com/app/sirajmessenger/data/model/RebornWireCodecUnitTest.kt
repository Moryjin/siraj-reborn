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
    fun groupPollTalliesMultipleDistinctVotersAndDeduplicatesChanges() {
        val wire = RebornWireCodec.encodePoll(
            pollId = "grp7",
            question = "أفضل وقت؟",
            options = listOf("صباحاً", "مساءً", "ليلاً"),
        )
        val poll = (RebornWireCodec.parse(wire) as ParsedRebornMessage.Poll).poll
        val msgs = listOf(
            ChatMessage(id = "m1", fromMe = true, text = RebornWireCodec.encodePollVote("grp7", 0, "صباحاً", "@me"), createdAtLabel = "10:00"),
            ChatMessage(id = "m2", fromMe = false, text = RebornWireCodec.encodePollVote("grp7", 0, "صباحاً", "@ali"), createdAtLabel = "10:01"),
            // @ali switches vote from 0 -> 1
            ChatMessage(id = "m3", fromMe = false, text = RebornWireCodec.encodePollVote("grp7", 1, "مساءً", "@ali"), createdAtLabel = "10:02"),
            ChatMessage(id = "m4", fromMe = false, text = RebornWireCodec.encodePollVote("grp7", 2, "ليلاً", "@sara"), createdAtLabel = "10:03"),
        )
        val tally = RebornWireCodec.computePollTally(msgs, poll)
        assertEquals(3, tally.totalVotes)
        assertEquals(listOf(1, 1, 1), tally.countsByOption)
        assertEquals(0, tally.myVotedIndex)
    }

    @Test
    fun additiveWireVersionDefaultsToOneAndParsesFutureTags() {
        assertEquals(1, RebornWireCodec.WIRE_VERSION)
        val v1Gift = RebornWireCodec.encodeEffect("هدية", RebornMessageEffect.GIFT_WRAP)
        assertEquals(1, RebornWireCodec.parseVersion(v1Gift))
        val v2Gift = "[v2] $v1Gift"
        assertEquals(2, RebornWireCodec.parseVersion(v2Gift))
        val parsed = RebornWireCodec.parse(v2Gift) as ParsedRebornMessage.Effect
        assertEquals("هدية", parsed.text)
    }

    @Test
    fun chatThemeCatalogHasEightDistinctThemes() {
        assertEquals(8, RebornChatTheme.entries.size)
        assertEquals(8, RebornChatTheme.entries.map { it.id }.toSet().size)
    }
}
