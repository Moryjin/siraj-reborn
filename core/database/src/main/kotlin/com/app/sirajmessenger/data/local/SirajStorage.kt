package com.app.sirajmessenger.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import androidx.room.withTransaction
import com.app.sirajmessenger.core.database.BlockedHandleEntity
import com.app.sirajmessenger.core.database.CommunityPostEntity
import com.app.sirajmessenger.core.database.ConversationEntity
import com.app.sirajmessenger.core.database.MessageEntity
import com.app.sirajmessenger.core.database.OutboxMessageEntity
import com.app.sirajmessenger.core.database.SafetyReportEntity
import com.app.sirajmessenger.core.database.SirajDatabase
import com.app.sirajmessenger.core.security.AndroidKeystoreVault
import com.app.sirajmessenger.core.security.SirajE2eeProtocol
import com.app.sirajmessenger.data.model.AiAssistantConfig
import com.app.sirajmessenger.data.model.AppLanguage
import com.app.sirajmessenger.data.model.AppThemeMode
import com.app.sirajmessenger.data.model.CallLogEntry
import com.app.sirajmessenger.data.model.ChatMessage
import com.app.sirajmessenger.data.model.ChatThread
import com.app.sirajmessenger.data.model.CommunityPost
import com.app.sirajmessenger.data.model.E2eePrivateIdentity
import com.app.sirajmessenger.data.model.IceServerConfig
import com.app.sirajmessenger.data.model.MediaAttachment
import com.app.sirajmessenger.data.model.MessageDeliveryStatus
import com.app.sirajmessenger.data.model.MessageReminder
import com.app.sirajmessenger.data.model.PostAudience
import com.app.sirajmessenger.data.model.PostComment
import com.app.sirajmessenger.data.model.QuickReplyTemplate
import com.app.sirajmessenger.data.model.RebornBubbleNote
import com.app.sirajmessenger.data.model.RebornChatCustomization
import com.app.sirajmessenger.data.model.RebornPowerCatalog
import com.app.sirajmessenger.data.model.ReplyReference
import com.app.sirajmessenger.data.model.ScheduledMessage
import com.app.sirajmessenger.data.model.SIRAJ_SCHEMA_VERSION
import com.app.sirajmessenger.data.model.SafetyReport
import com.app.sirajmessenger.data.model.SirajAccentPreset
import com.app.sirajmessenger.data.model.SirajGroupInfo
import com.app.sirajmessenger.data.model.SirajState
import com.app.sirajmessenger.data.model.SocialStory
import com.app.sirajmessenger.data.model.UserProfile
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.encodeToString
import java.io.File

private val Context.sirajPrefsDataStore: DataStore<Preferences> by preferencesDataStore(name = "siraj_prefs_v5")

/**
 * Production-grade local persistence backed by:
 * - Room SQLite (`siraj_v5.db`) for conversations, messages, offline outbox queue, posts & safety tables
 * - Jetpack DataStore (`siraj_prefs_v5`) for preferences, profile metadata & persistent Vault lockout
 * - Android Keystore AES-256-GCM encryption for cloud session JWTs
 * - Seamless one-time migration from legacy `siraj_state_v4.json` and plaintext SharedPreferences
 */
class SirajStorage(context: Context) {
    private val appContext = context.applicationContext
    private val db = SirajDatabase.getInstance(appContext)
    private val dataStore = appContext.sirajPrefsDataStore
    private val legacyStateFile = File(appContext.filesDir, "siraj_state_v4.json")
    private val securePrefs = appContext.getSharedPreferences("siraj_secure_prefs_v4", Context.MODE_PRIVATE)
    private val rebornJson = kotlinx.serialization.json.Json { ignoreUnknownKeys = true; encodeDefaults = true }
    private val writeMutex = Mutex()

    val pendingOutboxCount: Flow<Int> = db.outboxDao().observePendingCount()

    suspend fun loadState(): SirajState = withContext(Dispatchers.IO) {
        writeMutex.withLock {
            migrateLegacyJsonIfPresent()
            val prefs = dataStore.data.first()
            val convEntities = db.conversationDao().getAll()
            val msgByConv = db.messageDao().getAll().groupBy { it.conversationId }
            val posts = db.communityDao().getAll().map { it.toDomain() }
            val blocked = db.safetyDao().getBlocked().map { it.handle }
            val reports = db.safetyDao().getReports().map { it.toDomain() }

            val chats = convEntities.map { conv ->
                conv.toDomain(
                    messages = msgByConv[conv.id].orEmpty().map { it.toDomain() },
                )
            }

            SirajState(
                schemaVersion = SIRAJ_SCHEMA_VERSION,
                profile = UserProfile(
                    name = prefs[PREF_PROFILE_NAME].orEmpty(),
                    sirajId = prefs[PREF_PROFILE_ID].orEmpty(),
                    email = prefs[PREF_PROFILE_EMAIL].orEmpty(),
                    onboarded = prefs[PREF_ONBOARDED] ?: false,
                    level = prefs[PREF_LEVEL] ?: 1,
                    xp = prefs[PREF_XP] ?: 0,
                    xpToNext = prefs[PREF_XP_TO_NEXT] ?: 100,
                ),
                themeMode = runCatching {
                    AppThemeMode.valueOf(prefs[PREF_THEME] ?: AppThemeMode.DARK.name)
                }.getOrDefault(AppThemeMode.DARK),
                accentPreset = runCatching {
                    SirajAccentPreset.valueOf(prefs[PREF_ACCENT] ?: SirajAccentPreset.AMBER.name)
                }.getOrDefault(SirajAccentPreset.AMBER),
                language = runCatching {
                    AppLanguage.valueOf(prefs[PREF_LANGUAGE] ?: AppLanguage.ARABIC.name)
                }.getOrDefault(AppLanguage.ARABIC),
                screenshotProtectionEnabled = prefs[PREF_SCREENSHOT_PROTECT] ?: true,
                readReceipts = prefs[PREF_READ_RECEIPTS] ?: true,
                notificationsEnabled = prefs[PREF_NOTIFICATIONS] ?: true,
                chats = chats,
                posts = posts,
                stories = prefs[PREF_STORIES_JSON]?.let { raw ->
                    runCatching { LocalBackupEngine.json.decodeFromString<List<SocialStory>>(raw) }.getOrDefault(emptyList())
                }.orEmpty(),
                followingHandles = prefs[PREF_FOLLOWING_JSON]?.let { raw ->
                    runCatching { LocalBackupEngine.json.decodeFromString<List<String>>(raw) }.getOrDefault(emptyList())
                }.orEmpty(),
                callHistory = prefs[PREF_CALL_HISTORY_JSON]?.let { raw ->
                    runCatching { LocalBackupEngine.json.decodeFromString<List<CallLogEntry>>(raw) }.getOrDefault(emptyList())
                }.orEmpty(),
                iceServerConfig = prefs[PREF_ICE_CONFIG_JSON]?.let { raw ->
                    runCatching { LocalBackupEngine.json.decodeFromString<IceServerConfig>(raw) }.getOrNull()
                } ?: IceServerConfig(),
                aiConfig = prefs[PREF_AI_CONFIG_JSON]?.let { raw ->
                    runCatching { LocalBackupEngine.json.decodeFromString<AiAssistantConfig>(raw) }.getOrNull()
                } ?: AiAssistantConfig(),
                blockedHandles = blocked,
                reports = reports,
            )
        }
    }

    suspend fun saveState(state: SirajState) = withContext(Dispatchers.IO) {
        writeMutex.withLock {
            persistStateLocked(state)
        }
    }

    private suspend fun migrateLegacyJsonIfPresent() {
        if (!legacyStateFile.exists()) return
        val migrated = runCatching {
            val raw = legacyStateFile.readText(Charsets.UTF_8)
            val legacy = LocalBackupEngine.json.decodeFromString<SirajState>(raw)
            persistStateLocked(legacy)
            true
        }.getOrDefault(false)
        if (migrated) {
            legacyStateFile.delete()
            File(appContext.filesDir, "siraj_state_v4.json.tmp").delete()
        }
    }

    private suspend fun persistStateLocked(state: SirajState) {
        dataStore.edit { p ->
            p[PREF_PROFILE_NAME] = state.profile.name
            p[PREF_PROFILE_ID] = state.profile.sirajId
            p[PREF_PROFILE_EMAIL] = state.profile.email
            p[PREF_ONBOARDED] = state.profile.onboarded
            p[PREF_LEVEL] = state.profile.level
            p[PREF_XP] = state.profile.xp
            p[PREF_XP_TO_NEXT] = state.profile.xpToNext
            p[PREF_THEME] = state.themeMode.name
            p[PREF_ACCENT] = state.accentPreset.name
            p[PREF_LANGUAGE] = state.language.name
            p[PREF_SCREENSHOT_PROTECT] = state.screenshotProtectionEnabled
            p[PREF_READ_RECEIPTS] = state.readReceipts
            p[PREF_NOTIFICATIONS] = state.notificationsEnabled
            p[PREF_STORIES_JSON] = LocalBackupEngine.json.encodeToString(state.stories)
            p[PREF_FOLLOWING_JSON] = LocalBackupEngine.json.encodeToString(state.followingHandles)
            p[PREF_CALL_HISTORY_JSON] = LocalBackupEngine.json.encodeToString(state.callHistory.take(100))
            p[PREF_ICE_CONFIG_JSON] = LocalBackupEngine.json.encodeToString(state.iceServerConfig)
            p[PREF_AI_CONFIG_JSON] = LocalBackupEngine.json.encodeToString(state.aiConfig)
        }

        db.withTransaction {
            db.messageDao().deleteAll()
            db.conversationDao().deleteAll()
            db.communityDao().deleteAll()
            db.safetyDao().deleteAllBlocked()
            db.safetyDao().deleteAllReports()

            if (state.chats.isNotEmpty()) {
                db.conversationDao().upsertAll(state.chats.map { it.toEntity() })
                val allMessages = state.chats.flatMap { chat ->
                    chat.messages.distinctBy { it.id }.map { msg -> msg.toEntity(chat.id) }
                }
                if (allMessages.isNotEmpty()) {
                    db.messageDao().upsertAll(allMessages)
                }
            }
            if (state.posts.isNotEmpty()) {
                db.communityDao().upsertAll(state.posts.map { it.toEntity() })
            }
            if (state.blockedHandles.isNotEmpty()) {
                val now = System.currentTimeMillis()
                db.safetyDao().upsertBlocked(
                    state.blockedHandles.distinct().map { BlockedHandleEntity(it, now) },
                )
            }
            if (state.reports.isNotEmpty()) {
                db.safetyDao().upsertReports(state.reports.map { it.toEntity() })
            }
        }
    }

    // ---- Offline Outbox Queue (Room-backed) ----

    suspend fun enqueueOutbox(
        clientMsgId: String,
        conversationId: String,
        body: String,
        replyToId: String? = null,
    ) = withContext(Dispatchers.IO) {
        db.outboxDao().enqueue(
            OutboxMessageEntity(
                clientMsgId = clientMsgId,
                conversationId = conversationId,
                body = body,
                replyToId = replyToId,
                attemptCount = 0,
                createdAtMs = System.currentTimeMillis(),
                lastError = null,
            ),
        )
    }

    suspend fun pendingOutbox(): List<OutboxMessageEntity> = withContext(Dispatchers.IO) {
        db.outboxDao().getPending()
    }

    suspend fun removeOutbox(clientMsgId: String) = withContext(Dispatchers.IO) {
        db.outboxDao().remove(clientMsgId)
    }

    suspend fun recordOutboxFailure(clientMsgId: String, error: String?) = withContext(Dispatchers.IO) {
        db.outboxDao().recordFailure(clientMsgId, error)
    }

    fun getOrCreateDeviceId(): String {
        val existing = securePrefs.getString(KEY_DEVICE_ID, null)
        if (!existing.isNullOrBlank()) return existing
        val generated = "siraj-and-" + java.util.UUID.randomUUID().toString()
        securePrefs.edit().putString(KEY_DEVICE_ID, generated).apply()
        return generated
    }

    // ---- End-to-End Encryption (E2EE) Private Identity & Safety Numbers ----

    @Synchronized
    fun getOrCreateE2eeIdentity(): E2eePrivateIdentity {
        val raw = securePrefs.getString(KEY_E2EE_IDENTITY, null)
        if (!raw.isNullOrBlank()) {
            val decrypted = if (raw.startsWith("ks5:")) {
                AndroidKeystoreVault.decryptSecret(raw)
            } else raw
            if (!decrypted.isNullOrBlank()) {
                val parsed = runCatching {
                    LocalBackupEngine.json.decodeFromString<E2eePrivateIdentity>(decrypted)
                }.getOrNull()
                if (parsed != null) return parsed
            }
        }
        val created = SirajE2eeProtocol.generateIdentity(deviceId = getOrCreateDeviceId())
        saveE2eeIdentity(created)
        return created
    }

    @Synchronized
    fun saveE2eeIdentity(identity: E2eePrivateIdentity) {
        val serialized = LocalBackupEngine.json.encodeToString(identity)
        // H-01 fix: never fall back silently to plaintext when AndroidKeyStore fails
        val encrypted = encryptStrictOrThrow(serialized, "E2EE identity")
        securePrefs.edit().putString(KEY_E2EE_IDENTITY, encrypted).apply()
    }

    @Synchronized
    fun consumeE2eeOneTimePreKey(opkId: Int) {
        val current = getOrCreateE2eeIdentity()
        if (!current.oneTimePreKeyPrivs.containsKey(opkId)) return
        val updated = current.copy(
            oneTimePreKeyPrivs = current.oneTimePreKeyPrivs - opkId,
            oneTimePreKeyPubs = current.oneTimePreKeyPubs - opkId,
        )
        saveE2eeIdentity(updated)
    }

    fun loadReplayWindow(): Map<String, List<Int>> {
        val raw = securePrefs.getString(KEY_E2EE_REPLAY_WINDOW, null) ?: return emptyMap()
        return runCatching {
            LocalBackupEngine.json.decodeFromString<Map<String, List<Int>>>(raw)
        }.getOrDefault(emptyMap())
    }

    fun saveReplayWindow(state: Map<String, List<Int>>) {
        runCatching {
            val encoded = LocalBackupEngine.json.encodeToString(state)
            securePrefs.edit().putString(KEY_E2EE_REPLAY_WINDOW, encoded).apply()
        }
    }

    fun getVerifiedSafetyNumber(peerHandle: String): String? {
        val clean = peerHandle.trim().lowercase()
        return securePrefs.getString("${KEY_SAFETY_PREFIX}$clean", null)
    }

    fun saveVerifiedSafetyNumber(peerHandle: String, formatted60Digits: String) {
        val clean = peerHandle.trim().lowercase()
        securePrefs.edit().putString("${KEY_SAFETY_PREFIX}$clean", formatted60Digits).apply()
    }

    @Synchronized
    fun nextE2eeChainIndex(conversationId: String): Int {
        val key = "${KEY_CHAIN_IDX_PREFIX}$conversationId"
        val current = securePrefs.getInt(key, 0)
        securePrefs.edit().putInt(key, current + 1).apply()
        return current
    }

    // ---- Vault PIN (PBKDF2-HMAC-SHA256) + Persistent Lockout ----

    fun saveVaultPin(pin: String) {
        securePrefs.edit().putString(KEY_VAULT_PIN, VaultCrypto.hashPin(pin)).apply()
    }

    fun hasVaultPin(): Boolean = !securePrefs.getString(KEY_VAULT_PIN, null).isNullOrBlank()

    fun verifyVaultPin(pin: String): Boolean {
        val stored = securePrefs.getString(KEY_VAULT_PIN, null)
        val ok = VaultCrypto.verifyPin(pin, stored)
        if (ok && VaultCrypto.needsUpgrade(stored)) {
            saveVaultPin(pin)
        }
        return ok
    }

    fun loadLockoutSnapshot(): VaultPinLockout.Snapshot = VaultPinLockout.Snapshot(
        failedAttempts = securePrefs.getInt(KEY_LOCKOUT_ATTEMPTS, 0),
        lockedUntilMs = securePrefs.getLong(KEY_LOCKOUT_UNTIL, 0L),
        lockoutCount = securePrefs.getInt(KEY_LOCKOUT_COUNT, 0),
    )

    fun saveLockoutSnapshot(snapshot: VaultPinLockout.Snapshot) {
        securePrefs.edit()
            .putInt(KEY_LOCKOUT_ATTEMPTS, snapshot.failedAttempts)
            .putLong(KEY_LOCKOUT_UNTIL, snapshot.lockedUntilMs)
            .putInt(KEY_LOCKOUT_COUNT, snapshot.lockoutCount)
            .apply()
    }

    // ---- Cloud Session Tokens (Android Keystore AES-256-GCM Encrypted) ----

    fun saveCloudSession(accessToken: String, refreshToken: String, userId: String, email: String) {
        val encAccess = encryptStrictOrThrow(accessToken, "cloud access token")
        val encRefresh = encryptStrictOrThrow(refreshToken, "cloud refresh token")
        securePrefs.edit()
            .putString(KEY_ACCESS_TOKEN, encAccess)
            .putString(KEY_REFRESH_TOKEN, encRefresh)
            .putString(KEY_USER_ID, userId)
            .putString(KEY_USER_EMAIL, email)
            .apply()
    }

    fun loadCloudSession(): CloudSessionTokens? {
        val rawAccess = securePrefs.getString(KEY_ACCESS_TOKEN, null) ?: return null
        val rawRefresh = securePrefs.getString(KEY_REFRESH_TOKEN, null) ?: return null
        val uid = securePrefs.getString(KEY_USER_ID, null) ?: return null
        val email = securePrefs.getString(KEY_USER_EMAIL, null).orEmpty()

        val access = if (rawAccess.startsWith("ks5:")) {
            AndroidKeystoreVault.decryptSecret(rawAccess) ?: return null
        } else {
            // Transparent upgrade of legacy v4 plaintext token into Keystore encryption
            rawAccess
        }
        val refresh = if (rawRefresh.startsWith("ks5:")) {
            AndroidKeystoreVault.decryptSecret(rawRefresh) ?: return null
        } else {
            rawRefresh
        }
        if (!rawAccess.startsWith("ks5:") || !rawRefresh.startsWith("ks5:")) {
            saveCloudSession(access, refresh, uid, email)
        }
        return CloudSessionTokens(access, refresh, uid, email)
    }

    fun clearCloudSession() {
        securePrefs.edit()
            .remove(KEY_ACCESS_TOKEN)
            .remove(KEY_REFRESH_TOKEN)
            .remove(KEY_USER_ID)
            .remove(KEY_USER_EMAIL)
            .apply()
    }

    fun saveCustomSupabaseConfig(url: String, key: String) {
        val cleanUrl = url.trim().trimEnd('/')
        val cleanKey = key.trim()
        val encKey = encryptStrictOrThrow(cleanKey, "custom Supabase key")
        securePrefs.edit()
            .putString(KEY_CUSTOM_SUPA_URL, cleanUrl)
            .putString(KEY_CUSTOM_SUPA_KEY, encKey)
            .apply()
    }

    fun loadCustomSupabaseConfig(): Pair<String, String>? {
        val url = securePrefs.getString(KEY_CUSTOM_SUPA_URL, null)
        val rawKey = securePrefs.getString(KEY_CUSTOM_SUPA_KEY, null)
        if (url.isNullOrBlank() || rawKey.isNullOrBlank()) return null
        val key = if (rawKey.startsWith("ks5:")) {
            AndroidKeystoreVault.decryptSecret(rawKey) ?: return null
        } else {
            // Transparently upgrade legacy plaintext custom key into AndroidKeyStore
            runCatching { saveCustomSupabaseConfig(url, rawKey) }
            rawKey
        }
        return if (key.isNotBlank()) url to key else null
    }

    fun clearCustomSupabaseConfig() {
        securePrefs.edit()
            .remove(KEY_CUSTOM_SUPA_URL)
            .remove(KEY_CUSTOM_SUPA_KEY)
            .apply()
    }

    // ---- Milestone 13: Hardware Keystore-Encrypted AI Provider API Key (Isolated from Backups) ----

    fun saveAiApiKey(apiKey: String) {
        val clean = apiKey.trim()
        if (clean.isEmpty()) {
            clearAiApiKey()
            return
        }
        val encrypted = encryptStrictOrThrow(clean, "AI provider API key")
        securePrefs.edit().putString(KEY_AI_API_KEY, encrypted).apply()
    }

    private fun encryptStrictOrThrow(plaintext: String, label: String): String {
        val encrypted = runCatching { AndroidKeystoreVault.encryptSecret(plaintext) }
            .getOrElse { cause ->
                throw IllegalStateException("AndroidKeyStore encryption failed for $label; refusing plaintext storage", cause)
            }
        check(encrypted.startsWith("ks5:")) {
            "AndroidKeyStore produced unexpected output for $label; refusing plaintext storage"
        }
        return encrypted
    }

    fun loadAiApiKey(): String {
        val raw = securePrefs.getString(KEY_AI_API_KEY, null) ?: return ""
        return if (raw.startsWith("ks5:")) {
            AndroidKeystoreVault.decryptSecret(raw).orEmpty()
        } else raw
    }

    fun hasAiApiKey(): Boolean = !securePrefs.getString(KEY_AI_API_KEY, null).isNullOrBlank()

    fun clearAiApiKey() {
        securePrefs.edit().remove(KEY_AI_API_KEY).apply()
    }

    // ---- Siraj Reborn Messenger Extensions (Per-Chat Themes, Nicknames, Quick Emoji, Vanish & Bubble Notes) ----

    fun loadRebornCustomizations(): Map<String, RebornChatCustomization> {
        val raw = securePrefs.getString(KEY_REBORN_CUSTOMIZATIONS, null) ?: return emptyMap()
        return runCatching {
            rebornJson.decodeFromString<List<RebornChatCustomization>>(raw).associateBy { it.chatId }
        }.getOrDefault(emptyMap())
    }

    fun saveRebornCustomizations(map: Map<String, RebornChatCustomization>) {
        val encoded = rebornJson.encodeToString(map.values.toList())
        securePrefs.edit().putString(KEY_REBORN_CUSTOMIZATIONS, encoded).apply()
    }

    fun loadBubbleNotes(nowMs: Long = System.currentTimeMillis()): List<RebornBubbleNote> {
        val raw = securePrefs.getString(KEY_REBORN_BUBBLE_NOTES, null) ?: return emptyList()
        return runCatching {
            rebornJson.decodeFromString<List<RebornBubbleNote>>(raw).filter { it.expiresAtMs > nowMs }
        }.getOrDefault(emptyList())
    }

    fun saveBubbleNotes(notes: List<RebornBubbleNote>) {
        val encoded = rebornJson.encodeToString(notes)
        securePrefs.edit().putString(KEY_REBORN_BUBBLE_NOTES, encoded).apply()
    }

    fun loadScheduledMessages(): List<ScheduledMessage> {
        val raw = securePrefs.getString(KEY_REBORN_SCHEDULED_MSGS, null) ?: return emptyList()
        return runCatching { rebornJson.decodeFromString<List<ScheduledMessage>>(raw) }.getOrDefault(emptyList())
    }

    fun saveScheduledMessages(items: List<ScheduledMessage>) {
        securePrefs.edit().putString(KEY_REBORN_SCHEDULED_MSGS, rebornJson.encodeToString(items)).apply()
    }

    fun loadReminders(): List<MessageReminder> {
        val raw = securePrefs.getString(KEY_REBORN_REMINDERS, null) ?: return emptyList()
        return runCatching { rebornJson.decodeFromString<List<MessageReminder>>(raw) }.getOrDefault(emptyList())
    }

    fun saveReminders(items: List<MessageReminder>) {
        securePrefs.edit().putString(KEY_REBORN_REMINDERS, rebornJson.encodeToString(items)).apply()
    }

    fun loadQuickReplies(): List<QuickReplyTemplate> {
        val raw = securePrefs.getString(KEY_REBORN_QUICK_REPLIES, null) ?: return RebornPowerCatalog.defaultQuickReplies
        return runCatching {
            rebornJson.decodeFromString<List<QuickReplyTemplate>>(raw).ifEmpty { RebornPowerCatalog.defaultQuickReplies }
        }.getOrDefault(RebornPowerCatalog.defaultQuickReplies)
    }

    fun saveQuickReplies(items: List<QuickReplyTemplate>) {
        securePrefs.edit().putString(KEY_REBORN_QUICK_REPLIES, rebornJson.encodeToString(items)).apply()
    }

    fun loadConsumedViewOnceIds(): Set<String> {
        val raw = securePrefs.getString(KEY_REBORN_VIEW_ONCE_OPENED, null) ?: return emptySet()
        return runCatching { rebornJson.decodeFromString<List<String>>(raw).toSet() }.getOrDefault(emptySet())
    }

    fun saveConsumedViewOnceIds(ids: Set<String>) {
        securePrefs.edit().putString(KEY_REBORN_VIEW_ONCE_OPENED, rebornJson.encodeToString(ids.toList())).apply()
    }

    suspend fun wipeAllLocalData() = withContext(Dispatchers.IO) {
        writeMutex.withLock {
            securePrefs.edit().clear().commit()
            dataStore.edit { it.clear() }
            db.withTransaction {
                db.outboxDao().clearAll()
                db.messageDao().deleteAll()
                db.conversationDao().deleteAll()
                db.communityDao().deleteAll()
                db.safetyDao().deleteAllBlocked()
                db.safetyDao().deleteAllReports()
            }
            if (legacyStateFile.exists()) legacyStateFile.delete()
            appContext.cacheDir.listFiles()?.forEach { it.deleteRecursively() }
        }
    }

    data class CloudSessionTokens(
        val accessToken: String,
        val refreshToken: String,
        val userId: String,
        val email: String,
    )

    companion object {
        private val PREF_PROFILE_NAME = stringPreferencesKey("profile_name")
        private val PREF_PROFILE_ID = stringPreferencesKey("profile_siraj_id")
        private val PREF_PROFILE_EMAIL = stringPreferencesKey("profile_email")
        private val PREF_ONBOARDED = booleanPreferencesKey("profile_onboarded")
        private val PREF_LEVEL = intPreferencesKey("profile_level")
        private val PREF_XP = intPreferencesKey("profile_xp")
        private val PREF_XP_TO_NEXT = intPreferencesKey("profile_xp_next")
        private val PREF_THEME = stringPreferencesKey("theme_mode")
        private val PREF_ACCENT = stringPreferencesKey("accent_preset")
        private val PREF_LANGUAGE = stringPreferencesKey("app_language")
        private val PREF_SCREENSHOT_PROTECT = booleanPreferencesKey("screenshot_protection")
        private val PREF_READ_RECEIPTS = booleanPreferencesKey("read_receipts")
        private val PREF_NOTIFICATIONS = booleanPreferencesKey("notifications_enabled")
        private val PREF_STORIES_JSON = stringPreferencesKey("social_stories_json")
        private val PREF_FOLLOWING_JSON = stringPreferencesKey("social_following_json")
        private val PREF_CALL_HISTORY_JSON = stringPreferencesKey("call_history_json")
        private val PREF_ICE_CONFIG_JSON = stringPreferencesKey("ice_server_config_json")
        private val PREF_AI_CONFIG_JSON = stringPreferencesKey("ai_assistant_config_json")

        private const val KEY_DEVICE_ID = "siraj_device_id"
        private const val KEY_AI_API_KEY = "siraj_ai_api_key_ks5"
        private const val KEY_E2EE_IDENTITY = "siraj_e2ee_identity_v1"
        private const val KEY_E2EE_REPLAY_WINDOW = "siraj_e2ee_replay_window_v1"
        private const val KEY_SAFETY_PREFIX = "siraj_verified_sn_"
        private const val KEY_CHAIN_IDX_PREFIX = "siraj_e2ee_chain_"
        private const val KEY_VAULT_PIN = "vault_pin_hash"
        private const val KEY_LOCKOUT_ATTEMPTS = "vault_lockout_attempts"
        private const val KEY_LOCKOUT_UNTIL = "vault_lockout_until_ms"
        private const val KEY_LOCKOUT_COUNT = "vault_lockout_count"
        private const val KEY_ACCESS_TOKEN = "cloud_access_token"
        private const val KEY_REFRESH_TOKEN = "cloud_refresh_token"
        private const val KEY_USER_ID = "cloud_user_id"
        private const val KEY_USER_EMAIL = "cloud_user_email"
        private const val KEY_CUSTOM_SUPA_URL = "custom_supabase_url"
        private const val KEY_CUSTOM_SUPA_KEY = "custom_supabase_key"
        private const val KEY_REBORN_CUSTOMIZATIONS = "reborn_chat_customizations_v1"
        private const val KEY_REBORN_BUBBLE_NOTES = "reborn_bubble_notes_v1"
        private const val KEY_REBORN_SCHEDULED_MSGS = "reborn_scheduled_msgs_v1"
        private const val KEY_REBORN_REMINDERS = "reborn_reminders_v1"
        private const val KEY_REBORN_QUICK_REPLIES = "reborn_quick_replies_v1"
        private const val KEY_REBORN_VIEW_ONCE_OPENED = "reborn_view_once_opened_v1"
    }
}

private fun ChatThread.toEntity(): ConversationEntity = ConversationEntity(
    id = id,
    name = name,
    handle = handle,
    avatarColorHex = avatarColorHex,
    lastMessage = lastMessage,
    updatedAtLabel = updatedAtLabel,
    updatedAtMs = updatedAtMs,
    unreadCount = unreadCount,
    verified = verified,
    muted = muted,
    hidden = hidden,
    disappearingSeconds = disappearingSeconds,
    isCloud = isCloud,
    draftText = draftText,
    isGroup = isGroup,
    groupInfoJson = groupInfo?.let { LocalBackupEngine.json.encodeToString(it) },
)

private fun ConversationEntity.toDomain(messages: List<ChatMessage>): ChatThread = ChatThread(
    id = id,
    name = name,
    handle = handle,
    avatarColorHex = avatarColorHex,
    lastMessage = lastMessage,
    updatedAtLabel = updatedAtLabel,
    updatedAtMs = updatedAtMs,
    unreadCount = unreadCount,
    verified = verified,
    muted = muted,
    hidden = hidden,
    disappearingSeconds = disappearingSeconds,
    isCloud = isCloud,
    draftText = draftText,
    messages = messages,
    isGroup = isGroup,
    groupInfo = groupInfoJson?.let { raw ->
        runCatching { LocalBackupEngine.json.decodeFromString<SirajGroupInfo>(raw) }.getOrNull()
    },
)

private fun ChatMessage.toEntity(conversationId: String): MessageEntity = MessageEntity(
    id = id,
    conversationId = conversationId,
    fromMe = fromMe,
    text = text,
    createdAtLabel = createdAtLabel,
    createdAtMs = createdAtMs,
    replyToId = replyTo?.id,
    replyToText = replyTo?.text,
    replyToFromMe = replyTo?.fromMe,
    reactionsJson = LocalBackupEngine.json.encodeToString(reactions),
    saved = saved,
    pinned = pinned,
    expiresAtMs = expiresAtMs,
    deliveryStatus = deliveryStatus.name,
    editedAtMs = editedAtMs,
    clientMsgId = clientMsgId,
    attachmentJson = attachment?.let { LocalBackupEngine.json.encodeToString(it) },
)

private fun MessageEntity.toDomain(): ChatMessage = ChatMessage(
    id = id,
    fromMe = fromMe,
    text = text,
    createdAtLabel = createdAtLabel,
    createdAtMs = createdAtMs,
    replyTo = if (replyToId != null && replyToText != null) {
        ReplyReference(replyToId, replyToText, replyToFromMe ?: false)
    } else null,
    reactions = runCatching {
        LocalBackupEngine.json.decodeFromString<List<String>>(reactionsJson)
    }.getOrDefault(emptyList()),
    saved = saved,
    pinned = pinned,
    expiresAtMs = expiresAtMs,
    deliveryStatus = runCatching {
        MessageDeliveryStatus.valueOf(deliveryStatus)
    }.getOrDefault(MessageDeliveryStatus.SENT),
    editedAtMs = editedAtMs,
    clientMsgId = clientMsgId,
    attachment = attachmentJson?.let { raw ->
        runCatching { LocalBackupEngine.json.decodeFromString<MediaAttachment>(raw) }.getOrNull()
    },
)

private fun CommunityPost.toEntity(): CommunityPostEntity = CommunityPostEntity(
    id = id,
    authorName = authorName,
    authorHandle = authorHandle,
    text = text,
    createdAtLabel = createdAtLabel,
    createdAtMs = createdAtMs,
    liked = liked,
    saved = saved,
    likesCount = likesCount,
    audience = audience.name,
    commentsJson = LocalBackupEngine.json.encodeToString(comments),
)

private fun CommunityPostEntity.toDomain(): CommunityPost = CommunityPost(
    id = id,
    authorName = authorName,
    authorHandle = authorHandle,
    text = text,
    createdAtLabel = createdAtLabel,
    createdAtMs = createdAtMs,
    liked = liked,
    saved = saved,
    likesCount = likesCount,
    audience = runCatching { PostAudience.valueOf(audience) }.getOrDefault(PostAudience.PUBLIC),
    comments = runCatching { LocalBackupEngine.json.decodeFromString<List<PostComment>>(commentsJson) }.getOrDefault(emptyList()),
)

private fun SafetyReport.toEntity(): SafetyReportEntity = SafetyReportEntity(
    id = id,
    targetHandle = targetHandle,
    reason = reason,
    createdAtMs = createdAtMs,
)

private fun SafetyReportEntity.toDomain(): SafetyReport = SafetyReport(
    id = id,
    targetHandle = targetHandle,
    reason = reason,
    createdAtMs = createdAtMs,
)
