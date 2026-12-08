package com.app.sirajmessenger

import com.app.sirajmessenger.data.calls.SirajCallEngine
import com.app.sirajmessenger.data.cloud.GlobalRealtimeEvent
import com.app.sirajmessenger.data.cloud.SirajCloudClient
import com.app.sirajmessenger.data.local.LocalBackupEngine
import com.app.sirajmessenger.data.model.AppThemeMode
import com.app.sirajmessenger.data.model.SirajState
import com.app.sirajmessenger.data.security.SirajScreenshotRoastEngine
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SirajCallsAiUnitTest {

    @Test
    fun parsesWebRtcRealtimeCallSignalsAndIgnoresOwnEcho() {
        val frame = """
            {
              "event": "broadcast",
              "payload": {
                "event": "webrtc_signal",
                "payload": {
                  "kind": "offer",
                  "senderId": "peer-user-2",
                  "callType": "VIDEO",
                  "sdp": "v=0\r\no=- 123 2 IN IP4 127.0.0.1"
                }
              }
            }
        """.trimIndent()

        val parsed = SirajCallEngine.parseRealtimeCallSignal(frame, myUserId = "my-user-1")
        assertNotNull(parsed)
        assertEquals("offer", parsed?.kind)
        assertEquals("VIDEO", parsed?.callType)
        assertTrue(parsed?.sdp.orEmpty().startsWith("v=0"))

        // Own echo must be ignored
        assertNull(SirajCallEngine.parseRealtimeCallSignal(frame, myUserId = "peer-user-2"))
        assertEquals("02:05", SirajCallEngine.formatCallDuration(125))
    }

    @Test
    fun zeroAiArchitectureAndLiquidGlassThemesSerializeCleanly() {
        val defaultState = SirajState()
        assertEquals(AppThemeMode.LIQUID_GLASS_DARK, defaultState.themeMode)

        val lightGlassState = SirajState(themeMode = AppThemeMode.LIQUID_GLASS_LIGHT)
        val exported = LocalBackupEngine.exportJson(lightGlassState)
        assertTrue(exported.contains("LIQUID_GLASS_LIGHT"))
        assertFalse(exported.contains("aiConfig"))
        assertFalse(exported.contains("apiKey"))
        assertFalse(exported.contains("openai"))
        assertFalse(exported.contains("gemini"))
    }

    @Test
    fun parsesIncomingCallWithTopicAndGlobalInboxFrame() {
        val callFrame = """
            {
              "topic": "realtime:call:11111111-2222-3333-4444-555555555555",
              "event": "broadcast",
              "payload": {
                "event": "webrtc_signal",
                "payload": {
                  "kind": "offer",
                  "senderId": "caller-99",
                  "callerName": "موري",
                  "callerHandle": "@mori",
                  "callType": "AUDIO",
                  "sdp": "v=0"
                }
              }
            }
        """.trimIndent()
        val (convId, sig) = SirajCallEngine.parseRealtimeCallSignalWithTopic(callFrame, myUserId = "callee-1")!!
        assertEquals("11111111-2222-3333-4444-555555555555", convId)
        assertEquals("موري", sig.callerName)
        assertEquals("@mori", sig.callerHandle)

        val inboxFrame = """
            {
              "event": "postgres_changes",
              "payload": {
                "data": {
                  "table": "messages",
                  "type": "INSERT",
                  "record": {
                    "id": "m-99",
                    "conversation_id": "11111111-2222-3333-4444-555555555555",
                    "sender_id": "peer-2",
                    "body": "رسالة تلقائية حية",
                    "created_at": "2026-12-06T22:00:00Z"
                  }
                }
              }
            }
        """.trimIndent()
        val parsedInbox = SirajCloudClient.parseGlobalInboxFrame(inboxFrame, myUserId = "me-1")
        assertTrue(parsedInbox is GlobalRealtimeEvent.NewMessage)
        val msgEvent = parsedInbox as GlobalRealtimeEvent.NewMessage
        assertEquals("11111111-2222-3333-4444-555555555555", msgEvent.conversationId)
        assertEquals("رسالة تلقائية حية", msgEvent.message.text)
    }

    @Test
    fun screenshotRoastEngineHasExactly100UniqueRoastsAndTriggersAfterThirdAttempt() {
        assertEquals(100, SirajScreenshotRoastEngine.ROAST_MESSAGES.size)
        assertEquals(100, SirajScreenshotRoastEngine.ROAST_MESSAGES.distinct().size)

        val engine = SirajScreenshotRoastEngine(thresholdAttempts = 3)
        assertNull(engine.recordAttempt()) // #1
        assertNull(engine.recordAttempt()) // #2
        assertNull(engine.recordAttempt()) // #3

        val fourth = engine.recordAttempt() // #4 (> 3!)
        assertNotNull(fourth)
        assertEquals(4, fourth?.attemptNumber)
        assertTrue(fourth!!.message in SirajScreenshotRoastEngine.ROAST_MESSAGES)

        val seen = mutableSetOf<String>()
        repeat(15) {
            val ev = engine.recordAttempt()!!
            assertTrue("Should avoid repeating within last 15 roasts", seen.add(ev.message))
        }
    }
}
