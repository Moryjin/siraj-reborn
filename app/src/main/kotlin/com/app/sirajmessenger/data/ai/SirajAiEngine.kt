package com.app.sirajmessenger.data.ai

import com.app.sirajmessenger.data.model.AiAssistantConfig
import com.app.sirajmessenger.data.model.AiProviderType
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.buildJsonArray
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
 * Milestone 13: Strictly Opt-In, Privacy-Isolated AI Assistant Engine.
 *
 * Isolation Guarantees:
 * - Disabled by default (`AiAssistantConfig.enabled == false`).
 * - NEVER reads Room conversations, messages, Vault items, or contacts automatically.
 * - Sends ONLY text explicitly typed or pasted by the user in `AiAssistantScreen`.
 * - Supports BYOK OpenAI-compatible APIs, Google Gemini API, and self-hosted local Ollama.
 */
object SirajAiEngine {
    private val json = Json { ignoreUnknownKeys = true; isLenient = true }
    private val mediaJson = "application/json; charset=utf-8".toMediaType()
    private val http = OkHttpClient.Builder()
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(60, TimeUnit.SECONDS)
        .build()

    private const val SYSTEM_PROMPT =
        "أنت مساعد كتابي مساعد ومختصر يعمل بطلب صريح من مستخدم تطبيق سراج. أجب بدقة ووضوح وباللغة التي يخاطبك بها المستخدم."

    suspend fun ask(
        config: AiAssistantConfig,
        apiKey: String,
        userPrompt: String,
    ): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            if (!config.enabled) error("المساعد الذكي معطّل حالياً — فعّله أولاً من الإعدادات.")
            val cleanPrompt = userPrompt.trim()
            if (cleanPrompt.isEmpty()) error("أدخل نصاً أو سؤالاً أولاً.")
            if (config.provider != AiProviderType.OLLAMA_LOCAL && apiKey.isBlank()) {
                error("يرجى إدخال مفتاح API (يُحفظ مشفّراً في Android Keystore).")
            }

            val url = buildEndpointUrl(config)
            val bodyJson = buildRequestJson(config.provider, config.modelName, cleanPrompt)
            val reqBuilder = Request.Builder()
                .url(url)
                .post(bodyJson.toRequestBody(mediaJson))
                .addHeader("Content-Type", "application/json")

            buildAuthHeaders(config, apiKey).forEach { (header, value) ->
                reqBuilder.addHeader(header, value)
            }

            http.newCall(reqBuilder.build()).execute().use { resp ->
                val raw = resp.body?.string().orEmpty()
                if (!resp.isSuccessful) {
                    error("استجابة المزوّد (${resp.code}): ${raw.take(200)}")
                }
                parseReply(config.provider, raw)
                    ?: error("تعذر قراءة رد النموذج من استجابة المزوّد.")
            }
        }
    }

    fun buildAuthHeaders(config: AiAssistantConfig, apiKey: String): Map<String, String> {
        val cleanKey = apiKey.trim()
        if (cleanKey.isEmpty()) return emptyMap()
        return when (config.provider) {
            AiProviderType.OPENAI_COMPATIBLE -> mapOf("Authorization" to "Bearer $cleanKey")
            // H-07 fix: pass Gemini API key in HTTP header rather than URL query string
            AiProviderType.GEMINI -> mapOf("x-goog-api-key" to cleanKey)
            AiProviderType.OLLAMA_LOCAL -> emptyMap()
        }
    }

    fun buildEndpointUrl(config: AiAssistantConfig, @Suppress("UNUSED_PARAMETER") apiKey: String = ""): String {
        val base = config.baseUrl.trim().trimEnd('/')
        return when (config.provider) {
            AiProviderType.OPENAI_COMPATIBLE -> {
                if (base.endsWith("/chat/completions")) base else "$base/chat/completions"
            }
            AiProviderType.GEMINI -> {
                val model = config.modelName.trim().ifBlank { "gemini-2.0-flash" }
                val root = base.ifBlank { "https://generativelanguage.googleapis.com/v1beta" }
                "$root/models/$model:generateContent"
            }
            AiProviderType.OLLAMA_LOCAL -> {
                val root = base.ifBlank { "http://127.0.0.1:11434" }
                if (root.endsWith("/api/chat")) root else "$root/api/chat"
            }
        }
    }

    fun buildRequestJson(provider: AiProviderType, modelName: String, prompt: String): String {
        val model = modelName.trim().ifBlank {
            when (provider) {
                AiProviderType.OPENAI_COMPATIBLE -> "gpt-4o-mini"
                AiProviderType.GEMINI -> "gemini-2.0-flash"
                AiProviderType.OLLAMA_LOCAL -> "llama3.2"
            }
        }
        return when (provider) {
            AiProviderType.OPENAI_COMPATIBLE -> buildJsonObject {
                put("model", model)
                put(
                    "messages",
                    buildJsonArray {
                        add(buildJsonObject { put("role", "system"); put("content", SYSTEM_PROMPT) })
                        add(buildJsonObject { put("role", "user"); put("content", prompt) })
                    },
                )
            }.toString()

            AiProviderType.GEMINI -> buildJsonObject {
                put(
                    "contents",
                    buildJsonArray {
                        add(
                            buildJsonObject {
                                put("role", "user")
                                put(
                                    "parts",
                                    buildJsonArray {
                                        add(buildJsonObject { put("text", "$SYSTEM_PROMPT\n\n$prompt") })
                                    },
                                )
                            },
                        )
                    },
                )
            }.toString()

            AiProviderType.OLLAMA_LOCAL -> buildJsonObject {
                put("model", model)
                put("stream", false)
                put(
                    "messages",
                    buildJsonArray {
                        add(buildJsonObject { put("role", "system"); put("content", SYSTEM_PROMPT) })
                        add(buildJsonObject { put("role", "user"); put("content", prompt) })
                    },
                )
            }.toString()
        }
    }

    fun parseReply(provider: AiProviderType, rawResponse: String): String? = runCatching {
        val root = json.parseToJsonElement(rawResponse).jsonObject
        when (provider) {
            AiProviderType.OPENAI_COMPATIBLE -> {
                val choices = root["choices"] as? JsonArray ?: return null
                choices.firstOrNull()?.jsonObject?.get("message")?.jsonObject
                    ?.get("content")?.jsonPrimitive?.contentOrNull?.trim()
            }
            AiProviderType.GEMINI -> {
                val candidates = root["candidates"]?.jsonArray ?: return null
                val parts = candidates.firstOrNull()?.jsonObject?.get("content")?.jsonObject
                    ?.get("parts")?.jsonArray ?: return null
                parts.mapNotNull { it.jsonObject["text"]?.jsonPrimitive?.contentOrNull }
                    .joinToString("\n").trim().takeIf { it.isNotBlank() }
            }
            AiProviderType.OLLAMA_LOCAL -> {
                root["message"]?.jsonObject?.get("content")?.jsonPrimitive?.contentOrNull?.trim()
            }
        }
    }.getOrNull()
}
