package com.app.sirajmessenger.data.cloud

import com.app.sirajmessenger.data.model.RebornBubbleNote
import com.app.sirajmessenger.data.model.RebornChatCustomization
import com.app.sirajmessenger.data.model.RebornChatTheme
import com.app.sirajmessenger.data.model.isUuid
import com.app.sirajmessenger.data.model.normalizeSirajHandle
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.util.concurrent.TimeUnit

/**
 * Reborn-exclusive social sync client for migration 0010 (`reborn_chat_customizations` & `reborn_bubble_notes`).
 * Kept separate from `SirajCloudClient.kt` so core 38/38 parity with `Moryjin/siraj` remains byte-for-byte identical.
 */
class RebornSocialSyncClient(
    private val cloud: SirajCloudClient,
) {
    private val json = Json { ignoreUnknownKeys = true }
    private val jsonMime = "application/json; charset=utf-8".toMediaType()
    private val http = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(20, TimeUnit.SECONDS)
        .build()

    suspend fun upsertChatCustomization(
        conversationId: String,
        custom: RebornChatCustomization,
    ): Boolean = withContext(Dispatchers.IO) {
        if (!isUuid(conversationId)) return@withContext false
        val session = cloud.currentSession() ?: return@withContext false
        val (baseUrl, apiKey) = cloud.activeEndpoint()
        runCatching {
            val bodyJson = buildJsonObject {
                put("conversation_id", conversationId)
                put("user_id", session.userId)
                put("theme_id", custom.theme.id)
                put("peer_nickname", custom.nickname.take(60))
                put("quick_emoji", custom.quickReactionEmoji.take(8))
                put("vanish_mode", false)
            }.toString()
            val req = Request.Builder()
                .url("$baseUrl/rest/v1/reborn_chat_customizations?on_conflict=conversation_id,user_id")
                .header("apikey", apiKey)
                .header("Authorization", "Bearer ${session.accessToken}")
                .header("Prefer", "resolution=merge-duplicates,return=minimal")
                .post(bodyJson.toRequestBody(jsonMime))
                .build()
            http.newCall(req).execute().use { it.isSuccessful }
        }.getOrDefault(false)
    }

    suspend fun fetchMyChatCustomizations(): Map<String, RebornChatCustomization> = withContext(Dispatchers.IO) {
        val session = cloud.currentSession() ?: return@withContext emptyMap()
        val (baseUrl, apiKey) = cloud.activeEndpoint()
        runCatching {
            val req = Request.Builder()
                .url("$baseUrl/rest/v1/reborn_chat_customizations?user_id=eq.${session.userId}&select=conversation_id,theme_id,peer_nickname,quick_emoji")
                .header("apikey", apiKey)
                .header("Authorization", "Bearer ${session.accessToken}")
                .get()
                .build()
            http.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return@use emptyMap()
                val arr = json.parseToJsonElement(resp.body?.string().orEmpty()).jsonArray
                buildMap {
                    for (elem in arr) {
                        val o = elem.jsonObject
                        val convId = o["conversation_id"]?.jsonPrimitive?.contentOrNull ?: continue
                        val themeId = o["theme_id"]?.jsonPrimitive?.contentOrNull ?: RebornChatTheme.ELECTRIC_COBALT.id
                        val nick = o["peer_nickname"]?.jsonPrimitive?.contentOrNull.orEmpty()
                        val emoji = o["quick_emoji"]?.jsonPrimitive?.contentOrNull?.ifBlank { "👍" } ?: "👍"
                        val resolvedTheme = RebornChatTheme.entries.firstOrNull { it.id == themeId } ?: RebornChatTheme.ELECTRIC_COBALT
                        put(
                            convId,
                            RebornChatCustomization(
                                chatId = convId,
                                theme = resolvedTheme,
                                nickname = nick,
                                quickReactionEmoji = emoji,
                                vanishModeEnabled = false,
                            ),
                        )
                    }
                }
            }
        }.getOrDefault(emptyMap())
    }

    suspend fun publishBubbleNote(text: String, moodEmoji: String): Boolean = withContext(Dispatchers.IO) {
        val session = cloud.currentSession() ?: return@withContext false
        val (baseUrl, apiKey) = cloud.activeEndpoint()
        runCatching {
            // Clear user's previous active note first so each user has one crisp 24h status bubble
            clearMyBubbleNotes()
            val bodyJson = buildJsonObject {
                put("user_id", session.userId)
                put("mood_emoji", moodEmoji.ifBlank { "⚡" }.take(8))
                put("note_text", text.trim().take(90))
            }.toString()
            val req = Request.Builder()
                .url("$baseUrl/rest/v1/reborn_bubble_notes")
                .header("apikey", apiKey)
                .header("Authorization", "Bearer ${session.accessToken}")
                .header("Prefer", "return=minimal")
                .post(bodyJson.toRequestBody(jsonMime))
                .build()
            http.newCall(req).execute().use { it.isSuccessful }
        }.getOrDefault(false)
    }

    suspend fun clearMyBubbleNotes(): Boolean = withContext(Dispatchers.IO) {
        val session = cloud.currentSession() ?: return@withContext false
        val (baseUrl, apiKey) = cloud.activeEndpoint()
        runCatching {
            val req = Request.Builder()
                .url("$baseUrl/rest/v1/reborn_bubble_notes?user_id=eq.${session.userId}")
                .header("apikey", apiKey)
                .header("Authorization", "Bearer ${session.accessToken}")
                .delete()
                .build()
            http.newCall(req).execute().use { it.isSuccessful }
        }.getOrDefault(false)
    }

    suspend fun fetchActiveBubbleNotes(): List<RebornBubbleNote> = withContext(Dispatchers.IO) {
        val session = cloud.currentSession() ?: return@withContext emptyList()
        val (baseUrl, apiKey) = cloud.activeEndpoint()
        runCatching {
            val req = Request.Builder()
                .url("$baseUrl/rest/v1/reborn_bubble_notes?select=id,mood_emoji,note_text,created_at,expires_at,profiles(display_name,siraj_id)&order=created_at.desc&limit=30")
                .header("apikey", apiKey)
                .header("Authorization", "Bearer ${session.accessToken}")
                .get()
                .build()
            http.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return@use emptyList()
                val arr = json.parseToJsonElement(resp.body?.string().orEmpty()).jsonArray
                val now = System.currentTimeMillis()
                arr.mapNotNull { elem ->
                    val o = elem.jsonObject
                    val id = o["id"]?.jsonPrimitive?.contentOrNull ?: return@mapNotNull null
                    val text = o["note_text"]?.jsonPrimitive?.contentOrNull?.trim()?.takeIf { it.isNotBlank() }
                        ?: return@mapNotNull null
                    val mood = o["mood_emoji"]?.jsonPrimitive?.contentOrNull?.ifBlank { "⚡" } ?: "⚡"
                    val prof = o["profiles"]?.jsonObject
                    val name = prof?.get("display_name")?.jsonPrimitive?.contentOrNull?.ifBlank { "عضو سراج" } ?: "عضو سراج"
                    val handle = normalizeSirajHandle(prof?.get("siraj_id")?.jsonPrimitive?.contentOrNull ?: "siraj")
                    RebornBubbleNote(
                        id = id,
                        authorName = name,
                        authorHandle = handle,
                        text = text,
                        moodEmoji = mood,
                        createdAtMs = now,
                        expiresAtMs = now + 86_400_000L,
                    )
                }
            }
        }.getOrDefault(emptyList())
    }
}
