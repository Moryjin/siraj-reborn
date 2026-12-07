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
    fun goldenWireFixturesFromSirajV6AndRebornV1ParseDeterministically() {
        // Frozen golden wire strings (never generated inside this test) to catch wire drift
        val goldenGift = "🎁 [هدية] عيد مبارك"
        val goldenSpoiler = "🕶️ [مموّه] النص المخفي"
        val goldenPoll = "📊 [استطلاع|meet1] أين نجتمع؟ || المقهى | المكتب"
        val goldenLegacyVote = "🗳️ [تصويت|meet1|1] صوتت لـ: المكتب"
        val goldenNamedVote = "🗳️ [تصويت|meet1|0|@mori] صوتت لـ: المقهى"
        val goldenSticker = "🎨 [ملصق|core] ⚡ — سراج"
        val goldenLocation = "📍 [موقع] وسط المدينة | 32.88720,13.19130"
        val goldenContact = "👤 [بطاقة صديق] أحمد | @ahmad"
        val goldenPlainSirajV6 = "مرحباً من سراج v6.1.0"

        val gift = RebornWireCodec.parse(goldenGift) as ParsedRebornMessage.Effect
        assertEquals(RebornMessageEffect.GIFT_WRAP, gift.effect)
        assertEquals("عيد مبارك", gift.text)

        val spoiler = RebornWireCodec.parse(goldenSpoiler) as ParsedRebornMessage.Effect
        assertEquals(RebornMessageEffect.SPOILER, spoiler.effect)
        assertEquals("النص المخفي", spoiler.text)

        val poll = (RebornWireCodec.parse(goldenPoll) as ParsedRebornMessage.Poll).poll
        assertEquals("meet1", poll.pollId)
        assertEquals(listOf("المقهى", "المكتب"), poll.options)

        val legacyVote = (RebornWireCodec.parse(goldenLegacyVote) as ParsedRebornMessage.PollVote).vote
        assertEquals(1, legacyVote.optionIndex)
        assertEquals("", legacyVote.voterHandle)

        val namedVote = (RebornWireCodec.parse(goldenNamedVote) as ParsedRebornMessage.PollVote).vote
        assertEquals(0, namedVote.optionIndex)
        assertEquals("@mori", namedVote.voterHandle)

        val sticker = RebornWireCodec.parse(goldenSticker) as ParsedRebornMessage.Sticker
        assertEquals("core", sticker.packId)
        assertEquals("⚡", sticker.glyph)

        val loc = RebornWireCodec.parse(goldenLocation) as ParsedRebornMessage.LocationPin
        assertEquals("وسط المدينة", loc.label)
        assertEquals(32.8872, loc.lat, 0.0001)

        val contact = RebornWireCodec.parse(goldenContact) as ParsedRebornMessage.ContactCard
        assertEquals("@ahmad", contact.handle)

        val plain = RebornWireCodec.parse(goldenPlainSirajV6) as ParsedRebornMessage.Plain
        assertEquals(goldenPlainSirajV6, plain.text)
    }

    @Test
    fun chatThemeCatalogHasEightDistinctThemes() {
        assertEquals(8, RebornChatTheme.entries.size)
        assertEquals(8, RebornChatTheme.entries.map { it.id }.toSet().size)
    }
}
