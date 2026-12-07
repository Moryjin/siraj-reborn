package com.app.sirajmessenger

import com.app.sirajmessenger.data.ai.SirajAiEngine
import com.app.sirajmessenger.data.calls.SirajCallEngine
import com.app.sirajmessenger.data.cloud.GlobalRealtimeEvent
import com.app.sirajmessenger.data.cloud.SirajCloudClient
import com.app.sirajmessenger.data.local.LocalBackupEngine
import com.app.sirajmessenger.data.model.AiAssistantConfig
import com.app.sirajmessenger.data.model.AiProviderType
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
    fun buildsAndParsesAllThreeIsolatedAiProviders() {
        val openaiReq = SirajAiEngine.buildRequestJson(AiProviderType.OPENAI_COMPATIBLE, "gpt-4o-mini", "مرحبا")
        assertTrue(openaiReq.contains("gpt-4o-mini"))
        val openaiReply = SirajAiEngine.parseReply(
            AiProviderType.OPENAI_COMPATIBLE,
            """{"choices":[{"message":{"role":"assistant","content":"أهلاً بك في سراج"}}]}""",
        )
        assertEquals("أهلاً بك في سراج", openaiReply)

        val geminiCfg = AiAssistantConfig(enabled = true, provider = AiProviderType.GEMINI, baseUrl = "", modelName = "gemini-2.0-flash")
        val geminiUrl = SirajAiEngine.buildEndpointUrl(geminiCfg, apiKey = "TEST_KEY")
        assertTrue(geminiUrl.endsWith("gemini-2.0-flash:generateContent"))
        assertFalse(geminiUrl.contains("TEST_KEY"))
        assertEquals("TEST_KEY", SirajAiEngine.buildAuthHeaders(geminiCfg, "TEST_KEY")["x-goog-api-key"])
        val geminiReply = SirajAiEngine.parseReply(
            AiProviderType.GEMINI,
            """{"candidates":[{"content":{"parts":[{"text":"ملخص جاهز"}]}}]}""",
        )
        assertEquals("ملخص جاهز", geminiReply)

        val ollamaReply = SirajAiEngine.parseReply(
            AiProviderType.OLLAMA_LOCAL,
            """{"message":{"role":"assistant","content":"رد محلي من Ollama"}}""",
        )
        assertEquals("رد محلي من Ollama", ollamaReply)
    }

    @Test
    fun aiAssistantIsDisabledByDefaultAndConfigModelNeverCarriesSecretApiKeys() {
        val defaultState = SirajState()
        assertFalse(defaultState.aiConfig.enabled)

        // M-02 fix: test with an actively configured AI provider rather than an empty default state
        val configuredState = SirajState(
            aiConfig = AiAssistantConfig(
                enabled = true,
                provider = AiProviderType.OPENAI_COMPATIBLE,
                baseUrl = "https://api.example.invalid/v1",
                modelName = "gpt-4o-mini",
            ),
        )
        val secretKey = "sk-test-never-in-backup-987654"
        val headers = SirajAiEngine.buildAuthHeaders(configuredState.aiConfig, secretKey)
        assertEquals("Bearer $secretKey", headers["Authorization"])
        assertFalse(SirajAiEngine.buildEndpointUrl(configuredState.aiConfig, secretKey).contains(secretKey))

        // Confirm AiAssistantConfig schema has no apiKey field and backups never leak it
        val fieldNames = AiAssistantConfig::class.java.declaredFields.map { it.name.lowercase() }
        assertFalse(fieldNames.any { it.contains("apikey") || it.contains("secret") || it.contains("token") })
        val exported = LocalBackupEngine.exportJson(configuredState)
        assertFalse(exported.contains(secretKey))
        assertFalse(exported.contains("apiKey"))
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
