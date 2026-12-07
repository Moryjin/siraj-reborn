package com.app.sirajmessenger.data.cloud

import com.app.sirajmessenger.core.security.SirajE2eeProtocol
import com.app.sirajmessenger.data.local.SirajStorage
import com.app.sirajmessenger.data.model.ChatMessage
import com.app.sirajmessenger.data.model.CommunityPost
import com.app.sirajmessenger.data.model.E2eePublicKeyBundle
import com.app.sirajmessenger.data.model.PostAudience
import com.app.sirajmessenger.data.model.RegisteredDevice
import com.app.sirajmessenger.data.model.SocialStory
import com.app.sirajmessenger.data.model.isUuid
import java.net.URLEncoder
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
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
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import java.util.concurrent.TimeUnit

const val DEFAULT_SUPABASE_URL = "https://ujrstuexttuanfrjhrkw.supabase.co"
const val DEFAULT_SUPABASE_KEY = "sb_publishable_FJKc3FmXqiNoj21MDfBzxQ_FRbS6nKq"

@Serializable
data class CloudProfile(
    val id: String = "",
    @SerialName("siraj_id") val sirajId: String = "",
    @SerialName("display_name") val displayName: String = "",
    val verified: Boolean = false,
)

@Serializable
data class CloudConversationRow(
    @SerialName("conversation_id") val conversationId: String,
    val kind: String = "direct",
    @SerialName("peer_siraj_id") val peerSirajId: String? = null,
    @SerialName("peer_display_name") val peerDisplayName: String? = null,
    @SerialName("peer_verified") val peerVerified: Boolean = false,
    @SerialName("last_message_body") val lastMessageBody: String? = null,
    @SerialName("last_message_at") val lastMessageAt: String? = null,
)

@Serializable
data class DirectChatMatch(
    @SerialName("conversation_id") val conversationId: String,
    @SerialName("peer_siraj_id") val peerSirajId: String,
    @SerialName("peer_display_name") val peerDisplayName: String,
    @SerialName("peer_verified") val peerVerified: Boolean = false,
)

sealed class CloudAuthResult {
    data class SignedIn(val email: String, val userId: String, val profile: CloudProfile?) : CloudAuthResult()
    data class NeedsVerification(val email: String, val otpType: String) : CloudAuthResult()
    data class Error(val message: String) : CloudAuthResult()
}

sealed class RealtimeConversationEvent {
    data class MessageInserted(val message: ChatMessage) : RealtimeConversationEvent()
    data class MessageUpdated(val message: ChatMessage) : RealtimeConversationEvent()
    data class MessageDeleted(val messageId: String) : RealtimeConversationEvent()
    data class PeerTyping(val isTyping: Boolean) : RealtimeConversationEvent()
}

sealed class GlobalRealtimeEvent {
    data class NewMessage(val conversationId: String, val message: ChatMessage) : GlobalRealtimeEvent()
    data object MembershipChanged : GlobalRealtimeEvent()
}

object CloudErrorTranslator {
    fun translate(raw: String): String {
        val msg = raw.lowercase(Locale.ROOT)
        return when {
            "invalid login credentials" in msg -> "البريد الإلكتروني أو كلمة المرور غير صحيحة."
            "user already registered" in msg || "already been registered" in msg ->
                "هذا البريد مسجل مسبقاً. انتقل إلى «تسجيل الدخول» أو اطلب رمز دخول بالبريد."
            "email not confirmed" in msg ->
                "حسابك بحاجة لتأكيد البريد الإلكتروني أولاً. أدخل رمز التأكيد المرسل لبريدك."
            "token has expired" in msg || "invalid token" in msg || "otp" in msg ->
                "رمز التأكيد غير صحيح أو انتهت صلاحيته. اطلب رمزاً جديداً وحاول مجدداً."
            "rate limit" in msg || "only request this after" in msg ->
                "الرجاء الانتظار قليلاً قبل طلب رمز تأكيد جديد."
            "profiles_siraj_id_key" in msg || "duplicate key" in msg ->
                "معرّف سراج هذا مستخدم من شخص آخر. اختر معرّفاً مختلفاً."
            "user not found" in msg ->
                "لم يُعثر على مستخدم مسجل بهذا المعرّف في قاعدة بيانات سراج."
            "yourself" in msg ->
                "لا يمكنك بدء محادثة مباشرة مع نفسك — استخدم «ملاحظاتي الخاصة»."
            "unable to resolve host" in msg || "failed to connect" in msg || "timeout" in msg ->
                "تعذر الاتصال بالخادم السحابي. تحقق من الإنترنت وحاول مجدداً."
            else -> raw.ifBlank { "تعذر إتمام الطلب السحابي. حاول مجدداً." }
        }
    }
}

class SirajCloudClient(private val storage: SirajStorage) {
    private val json = Json { ignoreUnknownKeys = true; isLenient = true }
    private val jsonMedia = "application/json; charset=utf-8".toMediaType()
    private val http = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(20, TimeUnit.SECONDS)
        .writeTimeout(20, TimeUnit.SECONDS)
        .build()

    @Volatile
    private var liveSocket: WebSocket? = null
    @Volatile
    private var liveTopic: String? = null

    fun activeEndpoint(): Pair<String, String> =
        storage.loadCustomSupabaseConfig() ?: (DEFAULT_SUPABASE_URL to DEFAULT_SUPABASE_KEY)

    fun isCustomEndpoint(): Boolean = storage.loadCustomSupabaseConfig() != null

    fun currentSession(): SirajStorage.CloudSessionTokens? = storage.loadCloudSession()

    private fun extractError(body: String): String {
        return try {
            val obj = json.parseToJsonElement(body).jsonObject
            val raw = obj["msg"]?.jsonPrimitive?.contentOrNull
                ?: obj["error_description"]?.jsonPrimitive?.contentOrNull
                ?: obj["message"]?.jsonPrimitive?.contentOrNull
                ?: obj["error"]?.jsonPrimitive?.contentOrNull
                ?: body
            CloudErrorTranslator.translate(raw)
        } catch (_: Exception) {
            CloudErrorTranslator.translate(body)
        }
    }

    private fun postJson(
        path: String,
        payload: JsonObject,
        bearer: String? = null,
        preferReturn: Boolean = false,
    ): Pair<Int, String> {
        val (baseUrl, apiKey) = activeEndpoint()
        val reqBuilder = Request.Builder()
            .url("$baseUrl$path")
            .header("apikey", apiKey)
            .header("Content-Type", "application/json")
            .post(payload.toString().toRequestBody(jsonMedia))
        if (!bearer.isNullOrBlank()) {
            reqBuilder.header("Authorization", "Bearer $bearer")
        }
        if (preferReturn) {
            reqBuilder.header("Prefer", "return=representation")
        }
        http.newCall(reqBuilder.build()).execute().use { resp ->
            return resp.code to (resp.body?.string().orEmpty())
        }
    }

    private fun patchJson(
        path: String,
        payload: JsonObject,
        bearer: String,
    ): Pair<Int, String> {
        val (baseUrl, apiKey) = activeEndpoint()
        val req = Request.Builder()
            .url("$baseUrl$path")
            .header("apikey", apiKey)
            .header("Authorization", "Bearer $bearer")
            .header("Content-Type", "application/json")
            .patch(payload.toString().toRequestBody(jsonMedia))
            .build()
        http.newCall(req).execute().use { resp ->
            return resp.code to (resp.body?.string().orEmpty())
        }
    }

    private fun getJson(path: String, bearer: String): Pair<Int, String> {
        val (baseUrl, apiKey) = activeEndpoint()
        val req = Request.Builder()
            .url("$baseUrl$path")
            .header("apikey", apiKey)
            .header("Authorization", "Bearer $bearer")
            .get()
            .build()
        http.newCall(req).execute().use { resp ->
            return resp.code to (resp.body?.string().orEmpty())
        }
    }

    suspend fun signUp(
        email: String,
        password: String,
        displayName: String,
        sirajId: String,
    ): CloudAuthResult = withContext(Dispatchers.IO) {
        try {
            val cleanHandle = sirajId.trim().trimStart('@').lowercase(Locale.ROOT)
            val payload = buildJsonObject {
                put("email", email.trim().lowercase(Locale.ROOT))
                put("password", password)
                put(
                    "data",
                    buildJsonObject {
                        put("display_name", displayName.trim())
                        if (cleanHandle.length >= 2) put("siraj_id", cleanHandle)
                    },
                )
            }
            val (code, body) = postJson("/auth/v1/signup", payload)
            if (code !in 200..299) {
                return@withContext CloudAuthResult.Error(extractError(body))
            }
            val obj = json.parseToJsonElement(body).jsonObject
            val accessToken = obj["access_token"]?.jsonPrimitive?.contentOrNull
            val refreshToken = obj["refresh_token"]?.jsonPrimitive?.contentOrNull
            val userObj = obj["user"]?.jsonObject ?: obj
            val userId = userObj["id"]?.jsonPrimitive?.contentOrNull.orEmpty()
            val identities = userObj["identities"]?.jsonArray
            if (identities != null && identities.isEmpty()) {
                return@withContext CloudAuthResult.Error(
                    "هذا البريد الإلكتروني مسجل مسبقاً. انتقل إلى «تسجيل الدخول».",
                )
            }

            if (accessToken.isNullOrBlank() || refreshToken.isNullOrBlank()) {
                return@withContext CloudAuthResult.NeedsVerification(
                    email = email.trim().lowercase(Locale.ROOT),
                    otpType = "signup",
                )
            }

            storage.saveCloudSession(accessToken, refreshToken, userId, email.trim().lowercase(Locale.ROOT))
            val profile = runCatching { upsertMyProfile(cleanHandle, displayName.trim()) }.getOrNull()
                ?: fetchMyProfile()
            CloudAuthResult.SignedIn(email.trim().lowercase(Locale.ROOT), userId, profile)
        } catch (e: Exception) {
            CloudAuthResult.Error(CloudErrorTranslator.translate(e.message.orEmpty()))
        }
    }

    suspend fun signInWithPassword(
        email: String,
        password: String,
        displayName: String? = null,
        sirajId: String? = null,
    ): CloudAuthResult =
        withContext(Dispatchers.IO) {
            try {
                val normalized = email.trim().lowercase(Locale.ROOT)
                val payload = buildJsonObject {
                    put("email", normalized)
                    put("password", password)
                }
                val (code, body) = postJson("/auth/v1/token?grant_type=password", payload)
                if (code !in 200..299) {
                    if (body.lowercase(Locale.ROOT).contains("email not confirmed")) {
                        return@withContext CloudAuthResult.NeedsVerification(normalized, "signup")
                    }
                    return@withContext CloudAuthResult.Error(extractError(body))
                }
                val obj = json.parseToJsonElement(body).jsonObject
                val accessToken = obj["access_token"]?.jsonPrimitive?.contentOrNull.orEmpty()
                val refreshToken = obj["refresh_token"]?.jsonPrimitive?.contentOrNull.orEmpty()
                val userId = obj["user"]?.jsonObject?.get("id")?.jsonPrimitive?.contentOrNull.orEmpty()
                if (accessToken.isBlank() || userId.isBlank()) {
                    return@withContext CloudAuthResult.Error("استجابة غير مكتملة من خادم الحسابات.")
                }
                storage.saveCloudSession(accessToken, refreshToken, userId, normalized)
                val existing = fetchMyProfile()
                val profile = if (existing != null) {
                    existing
                } else if (!sirajId.isNullOrBlank() && !displayName.isNullOrBlank()) {
                    runCatching { upsertMyProfile(sirajId, displayName) }.getOrNull()
                } else {
                    null
                }
                CloudAuthResult.SignedIn(normalized, userId, profile)
            } catch (e: Exception) {
                CloudAuthResult.Error(CloudErrorTranslator.translate(e.message.orEmpty()))
            }
        }

    suspend fun sendLoginOtp(email: String): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val payload = buildJsonObject {
                put("email", email.trim().lowercase(Locale.ROOT))
                put("create_user", false)
            }
            val (code, body) = postJson("/auth/v1/otp", payload)
            if (code !in 200..299) error(extractError(body))
        }
    }

    suspend fun resendSignupOtp(email: String): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val payload = buildJsonObject {
                put("type", "signup")
                put("email", email.trim().lowercase(Locale.ROOT))
            }
            val (code, body) = postJson("/auth/v1/resend", payload)
            if (code !in 200..299) error(extractError(body))
        }
    }

    suspend fun requestPasswordRecovery(email: String): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val clean = email.trim().lowercase(Locale.ROOT)
            val payload = buildJsonObject { put("email", clean) }
            val (code, body) = postJson("/auth/v1/recover", payload)
            if (code !in 200..299) error(extractError(body))
        }
    }

    suspend fun verifyEmailOtp(
        email: String,
        token: String,
        otpType: String,
        displayName: String? = null,
        sirajId: String? = null,
    ): CloudAuthResult = withContext(Dispatchers.IO) {
        try {
            val cleanCode = token.replace(Regex("\\s+"), "")
            if (!Regex("^\\d{6,8}$").matches(cleanCode)) {
                return@withContext CloudAuthResult.Error("أدخل رمز التأكيد الرقمي (6 إلى 8 أرقام).")
            }
            val normalized = email.trim().lowercase(Locale.ROOT)
            val payload = buildJsonObject {
                put("email", normalized)
                put("token", cleanCode)
                put("type", otpType)
            }
            val (code, body) = postJson("/auth/v1/verify", payload)
            if (code !in 200..299) {
                return@withContext CloudAuthResult.Error(extractError(body))
            }
            val obj = json.parseToJsonElement(body).jsonObject
            val accessToken = obj["access_token"]?.jsonPrimitive?.contentOrNull.orEmpty()
            val refreshToken = obj["refresh_token"]?.jsonPrimitive?.contentOrNull.orEmpty()
            val userId = obj["user"]?.jsonObject?.get("id")?.jsonPrimitive?.contentOrNull.orEmpty()
            if (accessToken.isBlank() || userId.isBlank()) {
                return@withContext CloudAuthResult.Error("تعذر فتح الجلسة بعد التحقق.")
            }
            storage.saveCloudSession(accessToken, refreshToken, userId, normalized)
            val profile = if (!sirajId.isNullOrBlank() && !displayName.isNullOrBlank()) {
                runCatching { upsertMyProfile(sirajId, displayName) }.getOrNull() ?: fetchMyProfile()
            } else {
                fetchMyProfile()
            }
            CloudAuthResult.SignedIn(normalized, userId, profile)
        } catch (e: Exception) {
            CloudAuthResult.Error(CloudErrorTranslator.translate(e.message.orEmpty()))
        }
    }

    suspend fun signOut() = withContext(Dispatchers.IO) {
        val token = storage.loadCloudSession()?.accessToken
        if (!token.isNullOrBlank()) {
            runCatching { postJson("/auth/v1/logout", buildJsonObject {}, bearer = token) }
        }
        storage.clearCloudSession()
    }

    suspend fun signOutAllDevices(): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val token = storage.loadCloudSession()?.accessToken
            if (!token.isNullOrBlank()) {
                postJson("/auth/v1/logout?scope=global", buildJsonObject {}, bearer = token)
            }
            storage.clearCloudSession()
        }
    }

    suspend fun registerCurrentDevice(deviceName: String, appVersion: String = "5.1.0"): Result<Unit> =
        withContext(Dispatchers.IO) {
            runCatching {
                val payload = buildJsonObject {
                    put("p_device_id", storage.getOrCreateDeviceId())
                    put("p_device_name", deviceName.ifBlank { "Android Device" })
                    put("p_platform", "android")
                    put("p_app_version", appVersion)
                }
                withValidAuth { session ->
                    val (code, _) = postJson("/rest/v1/rpc/register_my_device", payload, bearer = session.accessToken)
                    code to (code in 200..299)
                }
                Unit
            }
        }

    suspend fun listMyDevices(): List<RegisteredDevice> = withContext(Dispatchers.IO) {
        val myDeviceId = storage.getOrCreateDeviceId()
        withValidAuth { session ->
            val (code, body) = getJson(
                "/rest/v1/user_devices?revoked_at=is.null&select=device_id,device_name,platform,app_version,last_seen_at&order=last_seen_at.desc",
                bearer = session.accessToken,
            )
            val list = if (code in 200..299) {
                runCatching {
                    json.parseToJsonElement(body).jsonArray.mapNotNull { elem ->
                        val o = elem.jsonObject
                        val id = o["device_id"]?.jsonPrimitive?.contentOrNull ?: return@mapNotNull null
                        RegisteredDevice(
                            deviceId = id,
                            deviceName = o["device_name"]?.jsonPrimitive?.contentOrNull ?: "جهاز أندرويد",
                            platform = o["platform"]?.jsonPrimitive?.contentOrNull ?: "android",
                            appVersion = o["app_version"]?.jsonPrimitive?.contentOrNull ?: "5.1.0",
                            lastSeenAtLabel = formatIsoTime(o["last_seen_at"]?.jsonPrimitive?.contentOrNull),
                            isCurrentDevice = id == myDeviceId,
                        )
                    }
                }.getOrDefault(emptyList())
            } else emptyList()
            code to list
        }.orEmpty()
    }

    suspend fun revokeDevice(deviceId: String): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val payload = buildJsonObject { put("p_device_id", deviceId) }
            val ok = withValidAuth { session ->
                val (code, _) = postJson("/rest/v1/rpc/revoke_my_device", payload, bearer = session.accessToken)
                code to (code in 200..299)
            } ?: false
            if (!ok) error("تعذر إلغاء الجلسة عن بُعد.")
        }
    }

    suspend fun deleteMyAccountData(): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val ok = withValidAuth { session ->
                val (code, _) = postJson("/rest/v1/rpc/delete_my_account_data", buildJsonObject {}, bearer = session.accessToken)
                code to (code in 200..299)
            } ?: false
            signOut()
            if (!ok) error("تم تسجيل الخروج محلياً؛ تأكد من تطبيق مهاجرة 0005 على الخادم.")
        }
    }

    suspend fun publishE2eeBundle(bundle: E2eePublicKeyBundle): Boolean = withContext(Dispatchers.IO) {
        val opksArray = JsonArray(
            bundle.oneTimePreKeys.map { opk ->
                buildJsonObject {
                    put("id", opk.id)
                    put("publicKeyB64", opk.publicKeyB64)
                }
            },
        )
        val payload = buildJsonObject {
            put("p_device_id", bundle.deviceId)
            put("p_identity_dh_pub", bundle.identityDhPubB64)
            put("p_identity_sign_pub", bundle.identitySignPubB64)
            put("p_signed_prekey_id", bundle.signedPreKeyId)
            put("p_signed_prekey_pub", bundle.signedPreKeyPubB64)
            put("p_signed_prekey_sig", bundle.signedPreKeySigB64)
            put("p_one_time_prekeys", opksArray)
        }
        withValidAuth { session ->
            val (code, _) = postJson("/rest/v1/rpc/publish_e2ee_bundle", payload, bearer = session.accessToken)
            code to (code in 200..299)
        } ?: false
    }

    suspend fun claimPeerE2eeBundle(peerHandle: String): E2eePublicKeyBundle? = withContext(Dispatchers.IO) {
        val payload = buildJsonObject { put("p_peer_handle", peerHandle) }
        withValidAuth { session ->
            val (code, body) = postJson("/rest/v1/rpc/claim_peer_e2ee_bundle", payload, bearer = session.accessToken)
            val parsed = if (code in 200..299 && body.isNotBlank() && body != "null") {
                runCatching {
                    val bundle = json.decodeFromString<E2eePublicKeyBundle>(body)
                    if (SirajE2eeProtocol.verifyPeerBundleSignature(bundle)) bundle else null
                }.getOrNull()
            } else null
            code to parsed
        }
    }

    /**
     * Milestone 7: Uploads a compressed image, voice note, or file to Supabase Storage (`siraj-media`)
     * and requests a time-limited signed URL for authenticated recipients.
     */
    suspend fun uploadMediaAttachment(
        conversationId: String,
        localFile: java.io.File,
        mimeType: String,
    ): String? = withContext(Dispatchers.IO) {
        val bytes = runCatching { localFile.readBytes() }.getOrNull() ?: return@withContext null
        withValidAuth { session ->
            val (baseUrl, apiKey) = activeEndpoint()
            val safeName = localFile.name.replace(Regex("[^a-zA-Z0-9._-]"), "_")
            val objectPath = "${session.userId}/$conversationId/$safeName"
            val req = Request.Builder()
                .url("$baseUrl/storage/v1/object/siraj-media/$objectPath")
                .addHeader("apikey", apiKey)
                .addHeader("Authorization", "Bearer ${session.accessToken}")
                .addHeader("Content-Type", mimeType)
                .addHeader("x-upsert", "true")
                .post(bytes.toRequestBody(mimeType.toMediaType()))
                .build()
            val uploadCode = runCatching {
                http.newCall(req).execute().use { it.code }
            }.getOrDefault(0)
            if (uploadCode !in 200..299) {
                return@withValidAuth uploadCode to null
            }
            // Request a 7-day signed download URL
            val signBody = buildJsonObject { put("expiresIn", 604800) }
            val (signCode, signResp) = postJson(
                "/storage/v1/object/sign/siraj-media/$objectPath",
                signBody,
                bearer = session.accessToken,
            )
            val signedUrl = if (signCode in 200..299) {
                runCatching {
                    val rel = json.parseToJsonElement(signResp).jsonObject["signedURL"]?.jsonPrimitive?.contentOrNull
                    if (!rel.isNullOrBlank()) "$baseUrl/storage/v1$rel" else null
                }.getOrNull()
            } else null
            uploadCode to (signedUrl ?: "$baseUrl/storage/v1/object/authenticated/siraj-media/$objectPath")
        }
    }

    // ---- Milestone 9: Cloud Groups & Invite RPCs ----

    suspend fun createCloudGroup(
        title: String,
        description: String,
        isPublic: Boolean,
        inviteCode: String,
    ): Pair<String, String>? = withContext(Dispatchers.IO) {
        val payload = buildJsonObject {
            put("p_title", title)
            put("p_description", description)
            put("p_is_public", isPublic)
            put("p_invite_code", inviteCode)
        }
        withValidAuth { session ->
            val (code, body) = postJson("/rest/v1/rpc/create_siraj_group", payload, bearer = session.accessToken)
            val parsed = if (code in 200..299 && body.isNotBlank()) {
                runCatching {
                    val obj = json.parseToJsonElement(body).jsonObject
                    val convId = obj["conversationId"]?.jsonPrimitive?.contentOrNull ?: return@runCatching null
                    val codeOut = obj["inviteCode"]?.jsonPrimitive?.contentOrNull ?: inviteCode
                    convId to codeOut
                }.getOrNull()
            } else null
            code to parsed
        }
    }

    suspend fun joinCloudGroupByInvite(inviteCode: String): Triple<String, String, String>? = withContext(Dispatchers.IO) {
        val payload = buildJsonObject { put("p_invite_code", inviteCode) }
        withValidAuth { session ->
            val (code, body) = postJson("/rest/v1/rpc/join_group_by_invite", payload, bearer = session.accessToken)
            val parsed = if (code in 200..299 && body.isNotBlank() && body != "null") {
                runCatching {
                    val obj = json.parseToJsonElement(body).jsonObject
                    val convId = obj["conversationId"]?.jsonPrimitive?.contentOrNull ?: return@runCatching null
                    val title = obj["title"]?.jsonPrimitive?.contentOrNull ?: "مجموعة سراج"
                    val desc = obj["description"]?.jsonPrimitive?.contentOrNull.orEmpty()
                    Triple(convId, title, desc)
                }.getOrNull()
            } else null
            code to parsed
        }
    }

    // ---- Milestone 10: Cloud Social Posts, Comments, Stories & Follows ----

    suspend fun publishCloudSocialPost(
        authorName: String,
        authorHandle: String,
        body: String,
        audience: PostAudience,
    ): Boolean = withContext(Dispatchers.IO) {
        withValidAuth { session ->
            val payload = buildJsonObject {
                put("author_id", session.userId)
                put("author_name", authorName)
                put("author_handle", authorHandle)
                put("body", body)
                put("audience", audience.name)
            }
            val (code, _) = postJson("/rest/v1/social_posts", payload, bearer = session.accessToken)
            code to (code in 200..299)
        } ?: false
    }

    suspend fun fetchCloudSocialPosts(): List<CommunityPost> = withContext(Dispatchers.IO) {
        withValidAuth { session ->
            val (code, body) = getJson(
                "/rest/v1/social_posts?select=id,author_name,author_handle,body,audience,likes_count,created_at&order=created_at.desc&limit=50",
                bearer = session.accessToken,
            )
            val list = if (code in 200..299) {
                runCatching {
                    json.parseToJsonElement(body).jsonArray.mapNotNull { elem ->
                        val o = elem.jsonObject
                        val id = o["id"]?.jsonPrimitive?.contentOrNull ?: return@mapNotNull null
                        val text = o["body"]?.jsonPrimitive?.contentOrNull ?: return@mapNotNull null
                        val createdIso = o["created_at"]?.jsonPrimitive?.contentOrNull
                        CommunityPost(
                            id = id,
                            authorName = o["author_name"]?.jsonPrimitive?.contentOrNull ?: "مستخدم سراج",
                            authorHandle = o["author_handle"]?.jsonPrimitive?.contentOrNull ?: "@siraj",
                            text = text,
                            createdAtLabel = formatIsoTime(createdIso),
                            createdAtMs = parseIsoMillis(createdIso),
                            likesCount = o["likes_count"]?.jsonPrimitive?.contentOrNull?.toIntOrNull() ?: 0,
                            audience = runCatching {
                                PostAudience.valueOf(o["audience"]?.jsonPrimitive?.contentOrNull ?: "PUBLIC")
                            }.getOrDefault(PostAudience.PUBLIC),
                        )
                    }
                }.getOrDefault(emptyList())
            } else emptyList()
            code to list
        }.orEmpty()
    }

    suspend fun publishCloudStory(
        authorName: String,
        authorHandle: String,
        text: String,
        bgColorHex: Long,
    ): Boolean = withContext(Dispatchers.IO) {
        withValidAuth { session ->
            val payload = buildJsonObject {
                put("author_id", session.userId)
                put("author_name", authorName)
                put("author_handle", authorHandle)
                put("text", text)
                put("bg_color_hex", bgColorHex)
            }
            val (code, _) = postJson("/rest/v1/social_stories", payload, bearer = session.accessToken)
            code to (code in 200..299)
        } ?: false
    }

    suspend fun fetchCloudStories(): List<SocialStory> = withContext(Dispatchers.IO) {
        withValidAuth { session ->
            val (code, body) = getJson(
                "/rest/v1/social_stories?select=id,author_name,author_handle,text,bg_color_hex,created_at,expires_at&order=created_at.desc&limit=30",
                bearer = session.accessToken,
            )
            val list = if (code in 200..299) {
                runCatching {
                    json.parseToJsonElement(body).jsonArray.mapNotNull { elem ->
                        val o = elem.jsonObject
                        val id = o["id"]?.jsonPrimitive?.contentOrNull ?: return@mapNotNull null
                        val text = o["text"]?.jsonPrimitive?.contentOrNull ?: return@mapNotNull null
                        val createdMs = parseIsoMillis(o["created_at"]?.jsonPrimitive?.contentOrNull)
                        val expiresMs = parseIsoMillis(o["expires_at"]?.jsonPrimitive?.contentOrNull)
                        SocialStory(
                            id = id,
                            authorName = o["author_name"]?.jsonPrimitive?.contentOrNull ?: "مستخدم سراج",
                            authorHandle = o["author_handle"]?.jsonPrimitive?.contentOrNull ?: "@siraj",
                            text = text,
                            bgColorHex = o["bg_color_hex"]?.jsonPrimitive?.contentOrNull?.toLongOrNull() ?: 0xFF1E3A8AL,
                            createdAtMs = createdMs,
                            expiresAtMs = expiresMs,
                        )
                    }
                }.getOrDefault(emptyList())
            } else emptyList()
            code to list
        }.orEmpty()
    }

    suspend fun syncCloudFollow(followingHandle: String, follow: Boolean): Boolean = withContext(Dispatchers.IO) {
        withValidAuth { session ->
            if (follow) {
                val payload = buildJsonObject {
                    put("follower_id", session.userId)
                    put("following_handle", followingHandle.lowercase(Locale.ROOT))
                }
                val (code, _) = postJson("/rest/v1/user_follows", payload, bearer = session.accessToken)
                code to (code in 200..299)
            } else {
                val encoded = URLEncoder.encode(followingHandle.lowercase(Locale.ROOT), "UTF-8")
                val (code, _) = deleteRequest(
                    "/rest/v1/user_follows?follower_id=eq.${session.userId}&following_handle=eq.$encoded",
                    bearer = session.accessToken,
                )
                code to (code in 200..299)
            }
        } ?: false
    }

    @Synchronized
    private fun refreshTokenBlocking(): SirajStorage.CloudSessionTokens? {
        val current = storage.loadCloudSession() ?: return null
        val payload = buildJsonObject { put("refresh_token", current.refreshToken) }
        val (code, body) = runCatching {
            postJson("/auth/v1/token?grant_type=refresh_token", payload)
        }.getOrNull() ?: return null
        if (code !in 200..299) return null
        val obj = runCatching { json.parseToJsonElement(body).jsonObject }.getOrNull() ?: return null
        val access = obj["access_token"]?.jsonPrimitive?.contentOrNull ?: return null
        val refresh = obj["refresh_token"]?.jsonPrimitive?.contentOrNull ?: current.refreshToken
        val uid = obj["user"]?.jsonObject?.get("id")?.jsonPrimitive?.contentOrNull ?: current.userId
        storage.saveCloudSession(access, refresh, uid, current.email)
        return SirajStorage.CloudSessionTokens(access, refresh, uid, current.email)
    }

    private inline fun <T> withValidAuth(block: (SirajStorage.CloudSessionTokens) -> Pair<Int, T>): T? {
        val session = storage.loadCloudSession() ?: return null
        val (code, value) = block(session)
        if (code != 401) return value
        val refreshed = refreshTokenBlocking() ?: return value
        return block(refreshed).second
    }

    suspend fun upsertMyProfile(sirajId: String, displayName: String): CloudProfile? =
        withContext(Dispatchers.IO) {
            val cleanHandle = sirajId.trim().trimStart('@').lowercase(Locale.ROOT)
            val payload = buildJsonObject {
                put("p_siraj_id", cleanHandle)
                put("p_display_name", displayName.trim())
            }
            withValidAuth { session ->
                val (code, body) = postJson("/rest/v1/rpc/upsert_my_profile", payload, bearer = session.accessToken)
                val parsed = if (code in 200..299) {
                    runCatching { json.decodeFromString<CloudProfile>(body) }.getOrNull()
                } else null
                code to parsed
            }
        }

    suspend fun fetchMyProfile(): CloudProfile? = withContext(Dispatchers.IO) {
        withValidAuth { session ->
            val (code, body) = getJson(
                "/rest/v1/profiles?id=eq.${session.userId}&select=id,siraj_id,display_name,verified",
                bearer = session.accessToken,
            )
            val parsed = if (code in 200..299) {
                runCatching { json.decodeFromString<List<CloudProfile>>(body).firstOrNull() }.getOrNull()
            } else null
            code to parsed
        }
    }

    suspend fun listMyConversations(): List<CloudConversationRow> = withContext(Dispatchers.IO) {
        withValidAuth { session ->
            val (code, body) = postJson("/rest/v1/rpc/list_my_conversations", buildJsonObject {}, bearer = session.accessToken)
            val list = if (code in 200..299) {
                runCatching { json.decodeFromString<List<CloudConversationRow>>(body) }.getOrDefault(emptyList())
            } else emptyList()
            code to list
        }.orEmpty()
    }

    suspend fun startDirectChat(targetHandle: String): Result<DirectChatMatch> =
        withContext(Dispatchers.IO) {
            val session = storage.loadCloudSession()
                ?: return@withContext Result.failure(IllegalStateException("سجّل دخولك بالبريد أولاً للبحث السحابي."))
            val payload = buildJsonObject {
                put("target_siraj_id", targetHandle.trim().trimStart('@').lowercase(Locale.ROOT))
            }
            var (code, body) = postJson("/rest/v1/rpc/start_direct_chat_with_handle", payload, bearer = session.accessToken)
            if (code == 401) {
                val refreshed = refreshTokenBlocking()
                if (refreshed != null) {
                    val retry = postJson("/rest/v1/rpc/start_direct_chat_with_handle", payload, bearer = refreshed.accessToken)
                    code = retry.first
                    body = retry.second
                }
            }
            if (code !in 200..299) {
                return@withContext Result.failure(IllegalStateException(extractError(body)))
            }
            val parsed = runCatching {
                val elem = json.parseToJsonElement(body)
                if (elem is JsonArray) {
                    json.decodeFromString<List<DirectChatMatch>>(body).firstOrNull()
                } else {
                    json.decodeFromString<DirectChatMatch>(body)
                }
            }.getOrNull()
            if (parsed != null) Result.success(parsed)
            else Result.failure(IllegalStateException("لم يُعثر على حساب بهذا المعرّف."))
        }

    suspend fun fetchMessages(conversationId: String): List<ChatMessage> = withContext(Dispatchers.IO) {
        if (!isUuid(conversationId)) return@withContext emptyList()
        withValidAuth { session ->
            val (code, body) = getJson(
                "/rest/v1/messages?conversation_id=eq.$conversationId&select=id,sender_id,body,reply_to_id,created_at,expires_at&order=created_at.desc&limit=100",
                bearer = session.accessToken,
            )
            val messages = if (code in 200..299) {
                parseMessageList(body, session.userId).reversed()
            } else emptyList()
            code to messages
        }.orEmpty()
    }

    private fun deleteRequest(path: String, bearer: String): Pair<Int, String> {
        val (baseUrl, apiKey) = activeEndpoint()
        val req = Request.Builder()
            .url("$baseUrl$path")
            .header("apikey", apiKey)
            .header("Authorization", "Bearer $bearer")
            .delete()
            .build()
        http.newCall(req).execute().use { resp ->
            return resp.code to (resp.body?.string().orEmpty())
        }
    }

    suspend fun deleteMessage(messageId: String): Result<Unit> = withContext(Dispatchers.IO) {
        if (!isUuid(messageId)) return@withContext Result.success(Unit)
        runCatching {
            val ok = withValidAuth { session ->
                val (code, _) = deleteRequest("/rest/v1/messages?id=eq.$messageId", bearer = session.accessToken)
                code to (code in 200..299)
            } ?: false
            if (!ok) error("تعذر حذف الرسالة من السحابة.")
        }
    }

    suspend fun editMessage(messageId: String, newBody: String): Result<Unit> = withContext(Dispatchers.IO) {
        if (!isUuid(messageId)) return@withContext Result.success(Unit)
        runCatching {
            val isoNow = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss'Z'", Locale.US).apply {
                timeZone = TimeZone.getTimeZone("UTC")
            }.format(Date())
            val payload = buildJsonObject {
                put("body", newBody)
                put("edited_at", isoNow)
            }
            val ok = withValidAuth { session ->
                val (code, _) = patchJson("/rest/v1/messages?id=eq.$messageId", payload, bearer = session.accessToken)
                code to (code in 200..299)
            } ?: false
            if (!ok) error("تعذر تحديث الرسالة على السحابة.")
        }
    }

    suspend fun toggleReaction(messageId: String, emoji: String, add: Boolean): Result<Unit> =
        withContext(Dispatchers.IO) {
            if (!isUuid(messageId)) return@withContext Result.success(Unit)
            runCatching {
                withValidAuth { session ->
                    if (add) {
                        val payload = buildJsonObject {
                            put("message_id", messageId)
                            put("user_id", session.userId)
                            put("emoji", emoji)
                        }
                        val (code, _) = postJson("/rest/v1/message_reactions", payload, bearer = session.accessToken)
                        code to (code in 200..299)
                    } else {
                        val enc = URLEncoder.encode(emoji, "UTF-8")
                        val (code, _) = deleteRequest(
                            "/rest/v1/message_reactions?message_id=eq.$messageId&user_id=eq.${session.userId}&emoji=eq.$enc",
                            bearer = session.accessToken,
                        )
                        code to (code in 200..299)
                    }
                }
                Unit
            }
        }

    suspend fun markConversationRead(conversationId: String): Result<Unit> = withContext(Dispatchers.IO) {
        if (!isUuid(conversationId)) return@withContext Result.success(Unit)
        runCatching {
            val payload = buildJsonObject { put("p_conversation_id", conversationId) }
            withValidAuth { session ->
                val (code, _) = postJson("/rest/v1/rpc/mark_conversation_read", payload, bearer = session.accessToken)
                code to (code in 200..299)
            }
            Unit
        }
    }

    suspend fun syncBlockHandle(targetHandle: String, block: Boolean): Result<Unit> = withContext(Dispatchers.IO) {
        val clean = targetHandle.trim().trimStart('@').lowercase(Locale.ROOT)
        if (clean.length < 2) return@withContext Result.success(Unit)
        runCatching {
            withValidAuth { session ->
                val (pCode, pBody) = getJson(
                    "/rest/v1/profiles?siraj_id=eq.$clean&select=id",
                    bearer = session.accessToken,
                )
                val peerId = if (pCode in 200..299) {
                    runCatching {
                        json.parseToJsonElement(pBody).jsonArray.firstOrNull()
                            ?.jsonObject?.get("id")?.jsonPrimitive?.contentOrNull
                    }.getOrNull()
                } else null
                if (peerId.isNullOrBlank()) return@withValidAuth pCode to false
                if (block) {
                    val payload = buildJsonObject {
                        put("blocker_id", session.userId)
                        put("blocked_id", peerId)
                    }
                    val (c, _) = postJson("/rest/v1/user_blocks", payload, bearer = session.accessToken)
                    c to (c in 200..299)
                } else {
                    val (c, _) = deleteRequest(
                        "/rest/v1/user_blocks?blocker_id=eq.${session.userId}&blocked_id=eq.$peerId",
                        bearer = session.accessToken,
                    )
                    c to (c in 200..299)
                }
            }
            Unit
        }
    }

    suspend fun submitCloudReport(targetHandle: String, reason: String): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val clean = targetHandle.trim().trimStart('@').lowercase(Locale.ROOT)
            withValidAuth { session ->
                val peerId = if (clean.length >= 2) {
                    val (pCode, pBody) = getJson("/rest/v1/profiles?siraj_id=eq.$clean&select=id", bearer = session.accessToken)
                    if (pCode in 200..299) {
                        runCatching {
                            json.parseToJsonElement(pBody).jsonArray.firstOrNull()
                                ?.jsonObject?.get("id")?.jsonPrimitive?.contentOrNull
                        }.getOrNull()
                    } else null
                } else null
                val payload = buildJsonObject {
                    put("reporter_id", session.userId)
                    if (!peerId.isNullOrBlank()) put("target_user_id", peerId)
                    put("reason", reason.trim().take(500))
                }
                val (c, _) = postJson("/rest/v1/content_reports", payload, bearer = session.accessToken)
                c to (c in 200..299)
            }
            Unit
        }
    }

    fun sendTypingIndicator(conversationId: String, isTyping: Boolean) {
        val sock = liveSocket ?: return
        val topic = liveTopic ?: return
        val session = storage.loadCloudSession() ?: return
        if (topic != "realtime:siraj-conv-$conversationId") return
        val frame = buildJsonObject {
            put("topic", topic)
            put("event", "broadcast")
            put("ref", System.currentTimeMillis().toString())
            put(
                "payload",
                buildJsonObject {
                    put("type", "broadcast")
                    put("event", "typing")
                    put(
                        "payload",
                        buildJsonObject {
                            put("user_id", session.userId)
                            put("is_typing", isTyping)
                        },
                    )
                },
            )
        }
        runCatching { sock.send(frame.toString()) }
    }

    suspend fun sendMessage(conversationId: String, text: String): Result<ChatMessage> =
        withContext(Dispatchers.IO) {
            if (!isUuid(conversationId)) {
                return@withContext Result.failure(IllegalArgumentException("local_chat"))
            }
            val session = storage.loadCloudSession()
                ?: return@withContext Result.failure(IllegalStateException("not_signed_in"))
            val payload = buildJsonObject {
                put("conversation_id", conversationId)
                put("sender_id", session.userId)
                put("body", text)
            }
            var (code, body) = postJson(
                "/rest/v1/messages",
                payload,
                bearer = session.accessToken,
                preferReturn = true,
            )
            if (code == 401) {
                val refreshed = refreshTokenBlocking()
                if (refreshed != null) {
                    val retry = postJson("/rest/v1/messages", payload, bearer = refreshed.accessToken, preferReturn = true)
                    code = retry.first
                    body = retry.second
                }
            }
            if (code !in 200..299) {
                return@withContext Result.failure(IllegalStateException(extractError(body)))
            }
            val msg = parseMessageList(body, session.userId).firstOrNull()
                ?: return@withContext Result.failure(IllegalStateException("empty_response"))
            Result.success(msg)
        }

    fun subscribeConversationEvents(conversationId: String): Flow<RealtimeConversationEvent> = callbackFlow {
        if (!isUuid(conversationId)) {
            close()
            return@callbackFlow
        }
        val topic = "realtime:siraj-conv-$conversationId"
        var activeSocket: WebSocket? = null
        var activeHeartbeat: kotlinx.coroutines.Job? = null
        var closedByCollector = false

        fun connect(attempt: Int) {
            if (closedByCollector || !isActive) return
            val session = storage.loadCloudSession() ?: return
            val (baseUrl, apiKey) = activeEndpoint()
            val wsUrl = baseUrl.replace("https://", "wss://").replace("http://", "ws://") +
                "/realtime/v1/websocket?apikey=$apiKey&vsn=1.0.0"
            val request = Request.Builder().url(wsUrl).build()
            var refCounter = 1

            val listener = object : WebSocketListener() {
                override fun onOpen(webSocket: WebSocket, response: Response) {
                    liveSocket = webSocket
                    liveTopic = topic
                    val joinFrame = buildJsonObject {
                        put("topic", topic)
                        put("event", "phx_join")
                        put("ref", (refCounter++).toString())
                        put(
                            "payload",
                            buildJsonObject {
                                put(
                                    "config",
                                    buildJsonObject {
                                        put("broadcast", buildJsonObject { put("self", false) })
                                        put(
                                            "postgres_changes",
                                            JsonArray(
                                                listOf(
                                                    buildJsonObject {
                                                        put("event", "*")
                                                        put("schema", "public")
                                                        put("table", "messages")
                                                        put("filter", "conversation_id=eq.$conversationId")
                                                    },
                                                ),
                                            ),
                                        )
                                    },
                                )
                                put("access_token", session.accessToken)
                            },
                        )
                    }
                    webSocket.send(joinFrame.toString())
                }

                override fun onMessage(webSocket: WebSocket, text: String) {
                    parseRealtimeFrame(text, session.userId)?.let { trySend(it) }
                }

                override fun onFailure(webSocket: WebSocket, t: Throwable, response: Response?) {
                    if (closedByCollector || !isActive) return
                    activeHeartbeat?.cancel()
                    val backoffMs = (2_000L * (1L shl attempt.coerceAtMost(4))).coerceAtMost(30_000L)
                    launch(Dispatchers.IO) {
                        delay(backoffMs)
                        connect(attempt + 1)
                    }
                }
            }

            activeSocket = http.newWebSocket(request, listener)
            activeHeartbeat?.cancel()
            activeHeartbeat = launch(Dispatchers.IO) {
                while (isActive) {
                    delay(28_000L)
                    val hb = buildJsonObject {
                        put("topic", "phoenix")
                        put("event", "heartbeat")
                        put("payload", buildJsonObject {})
                        put("ref", (refCounter++).toString())
                    }
                    activeSocket?.send(hb.toString())
                }
            }
        }

        connect(attempt = 0)

        awaitClose {
            closedByCollector = true
            if (liveTopic == topic) {
                liveSocket = null
                liveTopic = null
            }
            activeHeartbeat?.cancel()
            activeSocket?.close(1000, "closed")
        }
    }

    /**
     * Global live inbox Realtime listener (auto-syncs incoming messages & new conversations across all chats).
     */
    fun subscribeGlobalInboxEvents(): Flow<GlobalRealtimeEvent> = callbackFlow {
        val topic = "realtime:siraj-global-inbox"
        var activeSocket: WebSocket? = null
        var activeHeartbeat: kotlinx.coroutines.Job? = null
        var closedByCollector = false

        fun connect(attempt: Int) {
            if (closedByCollector || !isActive) return
            val session = storage.loadCloudSession() ?: return
            val (baseUrl, apiKey) = activeEndpoint()
            val wsUrl = baseUrl.replace("https://", "wss://").replace("http://", "ws://") +
                "/realtime/v1/websocket?apikey=$apiKey&vsn=1.0.0"
            val request = Request.Builder().url(wsUrl).build()
            var refCounter = 1

            val listener = object : WebSocketListener() {
                override fun onOpen(webSocket: WebSocket, response: Response) {
                    val joinFrame = buildJsonObject {
                        put("topic", topic)
                        put("event", "phx_join")
                        put("ref", (refCounter++).toString())
                        put(
                            "payload",
                            buildJsonObject {
                                put(
                                    "config",
                                    buildJsonObject {
                                        put(
                                            "postgres_changes",
                                            JsonArray(
                                                listOf(
                                                    buildJsonObject {
                                                        put("event", "INSERT")
                                                        put("schema", "public")
                                                        put("table", "messages")
                                                    },
                                                    buildJsonObject {
                                                        put("event", "INSERT")
                                                        put("schema", "public")
                                                        put("table", "conversation_members")
                                                    },
                                                ),
                                            ),
                                        )
                                    },
                                )
                                put("access_token", session.accessToken)
                            },
                        )
                    }
                    webSocket.send(joinFrame.toString())
                }

                override fun onMessage(webSocket: WebSocket, text: String) {
                    parseGlobalInboxFrame(text, session.userId)?.let { trySend(it) }
                }

                override fun onFailure(webSocket: WebSocket, t: Throwable, response: Response?) {
                    if (closedByCollector || !isActive) return
                    activeHeartbeat?.cancel()
                    val backoffMs = (2_000L * (1L shl attempt.coerceAtMost(4))).coerceAtMost(30_000L)
                    launch(Dispatchers.IO) {
                        delay(backoffMs)
                        connect(attempt + 1)
                    }
                }
            }

            activeSocket = http.newWebSocket(request, listener)
            activeHeartbeat?.cancel()
            activeHeartbeat = launch(Dispatchers.IO) {
                while (isActive) {
                    delay(25_000L)
                    val hb = buildJsonObject {
                        put("topic", "phoenix")
                        put("event", "heartbeat")
                        put("payload", buildJsonObject {})
                        put("ref", (refCounter++).toString())
                    }
                    activeSocket?.send(hb.toString())
                }
            }
        }

        connect(attempt = 0)

        awaitClose {
            closedByCollector = true
            activeHeartbeat?.cancel()
            activeSocket?.close(1000, "closed")
        }
    }

    private fun parseMessageList(rawJson: String, myUserId: String): List<ChatMessage> {
        return runCatching {
            val arr = json.parseToJsonElement(rawJson).jsonArray
            arr.mapNotNull { elem -> parseMessageRecord(elem.jsonObject, myUserId) }
        }.getOrDefault(emptyList())
    }

    private fun parseMessageRecord(obj: JsonObject, myUserId: String): ChatMessage? {
        val id = obj["id"]?.jsonPrimitive?.contentOrNull ?: return null
        val senderId = obj["sender_id"]?.jsonPrimitive?.contentOrNull.orEmpty()
        val body = obj["body"]?.jsonPrimitive?.contentOrNull?.takeIf { it.isNotBlank() } ?: return null
        val createdIso = obj["created_at"]?.jsonPrimitive?.contentOrNull
        val expiresIso = obj["expires_at"]?.jsonPrimitive?.contentOrNull
        return ChatMessage(
            id = id,
            fromMe = senderId == myUserId,
            text = body,
            createdAtLabel = formatIsoTime(createdIso),
            createdAtMs = parseIsoMillis(createdIso),
            expiresAtMs = expiresIso?.let { parseIsoMillis(it) },
        )
    }

    companion object {
        private val staticJson = Json { ignoreUnknownKeys = true; isLenient = true }

        fun parseRealtimeFrame(rawFrame: String, myUserId: String): RealtimeConversationEvent? {
            return runCatching {
                val frame = staticJson.parseToJsonElement(rawFrame).jsonObject
                when (frame["event"]?.jsonPrimitive?.contentOrNull) {
                    "postgres_changes" -> {
                        val data = frame["payload"]?.jsonObject?.get("data")?.jsonObject ?: return null
                        when (data["type"]?.jsonPrimitive?.contentOrNull?.uppercase(Locale.ROOT)) {
                            "INSERT" -> {
                                val rec = data["record"]?.jsonObject ?: return null
                                parseMessageRecordStatic(rec, myUserId)?.let { RealtimeConversationEvent.MessageInserted(it) }
                            }
                            "UPDATE" -> {
                                val rec = data["record"]?.jsonObject ?: return null
                                parseMessageRecordStatic(rec, myUserId)?.let { RealtimeConversationEvent.MessageUpdated(it) }
                            }
                            "DELETE" -> {
                                val oldId = data["old_record"]?.jsonObject?.get("id")?.jsonPrimitive?.contentOrNull
                                    ?: return null
                                RealtimeConversationEvent.MessageDeleted(oldId)
                            }
                            else -> null
                        }
                    }
                    "broadcast" -> {
                        val payload = frame["payload"]?.jsonObject ?: return null
                        if (payload["event"]?.jsonPrimitive?.contentOrNull != "typing") return null
                        val inner = payload["payload"]?.jsonObject ?: return null
                        val sender = inner["user_id"]?.jsonPrimitive?.contentOrNull.orEmpty()
                        if (sender == myUserId) return null
                        val typing = inner["is_typing"]?.jsonPrimitive?.contentOrNull?.toBooleanStrictOrNull() ?: false
                        RealtimeConversationEvent.PeerTyping(typing)
                    }
                    else -> null
                }
            }.getOrNull()
        }

        fun parseGlobalInboxFrame(rawFrame: String, myUserId: String): GlobalRealtimeEvent? {
            return runCatching {
                val frame = staticJson.parseToJsonElement(rawFrame).jsonObject
                if (frame["event"]?.jsonPrimitive?.contentOrNull != "postgres_changes") return null
                val data = frame["payload"]?.jsonObject?.get("data")?.jsonObject ?: return null
                val table = data["table"]?.jsonPrimitive?.contentOrNull.orEmpty()
                when (table) {
                    "messages" -> {
                        val rec = data["record"]?.jsonObject ?: return null
                        val convId = rec["conversation_id"]?.jsonPrimitive?.contentOrNull ?: return null
                        val msg = parseMessageRecordStatic(rec, myUserId) ?: return null
                        GlobalRealtimeEvent.NewMessage(convId, msg)
                    }
                    "conversation_members" -> GlobalRealtimeEvent.MembershipChanged
                    else -> null
                }
            }.getOrNull()
        }

        private fun parseMessageRecordStatic(obj: JsonObject, myUserId: String): ChatMessage? {
            val id = obj["id"]?.jsonPrimitive?.contentOrNull ?: return null
            val senderId = obj["sender_id"]?.jsonPrimitive?.contentOrNull.orEmpty()
            val body = obj["body"]?.jsonPrimitive?.contentOrNull?.takeIf { it.isNotBlank() } ?: return null
            val createdIso = obj["created_at"]?.jsonPrimitive?.contentOrNull
            val expiresIso = obj["expires_at"]?.jsonPrimitive?.contentOrNull
            val editedIso = obj["edited_at"]?.jsonPrimitive?.contentOrNull
            return ChatMessage(
                id = id,
                fromMe = senderId == myUserId,
                text = body,
                createdAtLabel = formatIsoTime(createdIso),
                createdAtMs = parseIsoMillis(createdIso),
                expiresAtMs = expiresIso?.let { parseIsoMillis(it) },
                editedAtMs = editedIso?.let { parseIsoMillis(it) },
            )
        }

        fun formatIsoTime(iso: String?): String {
            if (iso.isNullOrBlank()) return "الآن"
            val ms = parseIsoMillis(iso)
            val fmt = SimpleDateFormat("HH:mm", Locale.US)
            return fmt.format(Date(ms))
        }

        fun parseIsoMillis(iso: String?): Long {
            if (iso.isNullOrBlank()) return System.currentTimeMillis()
            val cleaned = iso.replace(Regex("\\.\\d+"), "").replace("+00:00", "Z")
            val patterns = listOf("yyyy-MM-dd'T'HH:mm:ss'Z'", "yyyy-MM-dd'T'HH:mm:ssX")
            for (pattern in patterns) {
                val parsed = runCatching {
                    SimpleDateFormat(pattern, Locale.US).apply {
                        timeZone = TimeZone.getTimeZone("UTC")
                    }.parse(cleaned)?.time
                }.getOrNull()
                if (parsed != null) return parsed
            }
            return System.currentTimeMillis()
        }
    }
}
