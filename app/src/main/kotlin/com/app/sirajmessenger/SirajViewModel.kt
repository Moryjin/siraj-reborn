package com.app.sirajmessenger

import android.app.Application
import android.net.Uri
import android.os.Build
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.app.sirajmessenger.core.security.ReplayWindowTracker
import com.app.sirajmessenger.core.security.SirajE2eeProtocol
import com.app.sirajmessenger.core.security.SirajMediaCipher
import com.app.sirajmessenger.core.security.SirajSafetyNumber
import com.app.sirajmessenger.data.ai.SirajAiEngine
import com.app.sirajmessenger.data.bubbles.RebornBubbleHelper
import com.app.sirajmessenger.data.calls.ActiveCallUiState
import com.app.sirajmessenger.data.calls.IncomingCallOffer
import com.app.sirajmessenger.data.calls.SirajCallEngine
import com.app.sirajmessenger.data.cloud.CloudAuthResult
import com.app.sirajmessenger.data.cloud.GlobalRealtimeEvent
import com.app.sirajmessenger.data.cloud.RealtimeConversationEvent
import com.app.sirajmessenger.data.cloud.RebornSchedulerWorker
import com.app.sirajmessenger.data.cloud.RebornSocialSyncClient
import com.app.sirajmessenger.data.cloud.SirajCloudClient
import com.app.sirajmessenger.data.cloud.SirajOutboxWorker
import com.app.sirajmessenger.data.security.ScreenshotRoastEvent
import com.app.sirajmessenger.data.security.SirajScreenshotRoastEngine
import com.app.sirajmessenger.data.lan.LanRoomEngine
import com.app.sirajmessenger.data.lan.LanRoomUiState
import com.app.sirajmessenger.data.local.BackupParseResult
import com.app.sirajmessenger.data.local.LocalBackupEngine
import com.app.sirajmessenger.data.local.SirajStorage
import com.app.sirajmessenger.data.local.VaultCrypto
import com.app.sirajmessenger.data.local.VaultPinLockout
import com.app.sirajmessenger.data.media.SirajMediaEngine
import com.app.sirajmessenger.data.media.VoicePlaybackState
import com.app.sirajmessenger.data.media.VoiceRecordingState
import com.app.sirajmessenger.data.model.AiAssistantConfig
import com.app.sirajmessenger.data.model.AiChatMessage
import com.app.sirajmessenger.data.model.AppLanguage
import com.app.sirajmessenger.data.model.AppThemeMode
import com.app.sirajmessenger.data.model.CallLogEntry
import com.app.sirajmessenger.data.model.CallType
import com.app.sirajmessenger.data.model.ChatMessage
import com.app.sirajmessenger.data.model.ChatThread
import com.app.sirajmessenger.data.model.CommunityPost
import com.app.sirajmessenger.data.model.E2eePublicKeyBundle
import com.app.sirajmessenger.data.model.GroupMember
import com.app.sirajmessenger.data.model.GroupRbac
import com.app.sirajmessenger.data.model.GroupRole
import com.app.sirajmessenger.data.model.IceServerConfig
import com.app.sirajmessenger.data.model.MediaAttachment
import com.app.sirajmessenger.data.model.MediaAttachmentType
import com.app.sirajmessenger.data.model.MessageDeliveryStatus
import com.app.sirajmessenger.data.model.MessageReminder
import com.app.sirajmessenger.data.model.PostAudience
import com.app.sirajmessenger.data.model.PostComment
import com.app.sirajmessenger.data.model.QuickReplyTemplate
import com.app.sirajmessenger.data.model.RebornBubbleNote
import com.app.sirajmessenger.data.model.RebornChatCustomization
import com.app.sirajmessenger.data.model.RebornChatTheme
import com.app.sirajmessenger.data.model.RebornMessageEffect
import com.app.sirajmessenger.data.model.RebornSticker
import com.app.sirajmessenger.data.model.RebornWireCodec
import com.app.sirajmessenger.data.model.RegisteredDevice
import com.app.sirajmessenger.data.model.ReplyReference
import com.app.sirajmessenger.data.model.ScheduledMessage
import com.app.sirajmessenger.data.model.SELF_NOTES_CHAT_ID
import com.app.sirajmessenger.data.model.SafetyNumberInfo
import com.app.sirajmessenger.data.model.SafetyReport
import com.app.sirajmessenger.data.model.SirajAccentPreset
import com.app.sirajmessenger.data.model.SirajGroupInfo
import com.app.sirajmessenger.data.model.SirajMediaWireCodec
import com.app.sirajmessenger.data.model.SirajState
import com.app.sirajmessenger.data.model.SocialStory
import com.app.sirajmessenger.data.offline.BluetoothRoomEngine
import com.app.sirajmessenger.data.offline.BluetoothRoomUiState
import com.app.sirajmessenger.data.model.isUuid
import com.app.sirajmessenger.data.model.normalizeSirajHandle
import com.app.sirajmessenger.data.qr.ParsedSirajInvite
import com.app.sirajmessenger.data.qr.QrCodeUtils
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class SirajViewModel(application: Application) : AndroidViewModel(application) {
    val storage = SirajStorage(application)
    val cloud = SirajCloudClient(storage)
    val rebornSocialSync = RebornSocialSyncClient(cloud)
    val lanEngine = LanRoomEngine(application)
    val bluetoothEngine = BluetoothRoomEngine(application)
    val mediaEngine = SirajMediaEngine(application)
    val callEngine = SirajCallEngine(application, cloud)
    val vaultLockout = VaultPinLockout().apply {
        restore(storage.loadLockoutSnapshot())
    }

    private val _pendingDeepLink = MutableStateFlow<ParsedSirajInvite?>(null)
    val pendingDeepLink: StateFlow<ParsedSirajInvite?> = _pendingDeepLink.asStateFlow()

    private val _state = MutableStateFlow(SirajState())
    val state: StateFlow<SirajState> = _state.asStateFlow()

    private val _hydrated = MutableStateFlow(false)
    val hydrated: StateFlow<Boolean> = _hydrated.asStateFlow()

    private val _cloudSignedIn = MutableStateFlow(storage.loadCloudSession() != null)
    val cloudSignedIn: StateFlow<Boolean> = _cloudSignedIn.asStateFlow()

    private val _vaultConfigured = MutableStateFlow(storage.hasVaultPin())
    val vaultConfigured: StateFlow<Boolean> = _vaultConfigured.asStateFlow()

    private val _syncingInbox = MutableStateFlow(false)
    val syncingInbox: StateFlow<Boolean> = _syncingInbox.asStateFlow()

    private val _peerTypingChatId = MutableStateFlow<String?>(null)
    val peerTypingChatId: StateFlow<String?> = _peerTypingChatId.asStateFlow()

    private val _registeredDevices = MutableStateFlow<List<RegisteredDevice>>(emptyList())
    val registeredDevices: StateFlow<List<RegisteredDevice>> = _registeredDevices.asStateFlow()

    private val _e2eePublished = MutableStateFlow(false)
    val e2eePublished: StateFlow<Boolean> = _e2eePublished.asStateFlow()

    private val peerBundleCache = java.util.concurrent.ConcurrentHashMap<String, E2eePublicKeyBundle>()
    private val e2eeReplayTracker = ReplayWindowTracker(
        maxTrackedKeys = 2048,
        onUpdated = { state -> storage.saveReplayWindow(state) },
    ).apply {
        importState(storage.loadReplayWindow())
    }

    val pendingOutboxCount: StateFlow<Int> = storage.pendingOutboxCount
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), 0)

    val lanState: StateFlow<LanRoomUiState> = lanEngine.state
    val bluetoothState: StateFlow<BluetoothRoomUiState> = bluetoothEngine.state
    val voiceRecordingState: StateFlow<VoiceRecordingState> = mediaEngine.recordingState
    val voicePlaybackState: StateFlow<VoicePlaybackState> = mediaEngine.playbackState
    val activeCallState: StateFlow<ActiveCallUiState> = callEngine.state
    val incomingCallState: StateFlow<IncomingCallOffer?> = callEngine.incomingCall

    val screenshotRoastEngine = SirajScreenshotRoastEngine()
    private val _activeScreenshotRoast = MutableStateFlow<ScreenshotRoastEvent?>(null)
    val activeScreenshotRoast: StateFlow<ScreenshotRoastEvent?> = _activeScreenshotRoast.asStateFlow()

    // ---- Siraj Reborn Messenger State (Per-Chat Themes, Nicknames, Quick Emoji, Vanish & Bubble Notes) ----
    private val _chatCustomizations = MutableStateFlow(storage.loadRebornCustomizations())
    val chatCustomizations: StateFlow<Map<String, RebornChatCustomization>> = _chatCustomizations.asStateFlow()

    private val _bubbleNotes = MutableStateFlow(storage.loadBubbleNotes())
    val bubbleNotes: StateFlow<List<RebornBubbleNote>> = _bubbleNotes.asStateFlow()

    // ---- Siraj Reborn v1.1 Power Features State ----
    private val _scheduledMessages = MutableStateFlow(storage.loadScheduledMessages())
    val scheduledMessages: StateFlow<List<ScheduledMessage>> = _scheduledMessages.asStateFlow()

    private val _reminders = MutableStateFlow(storage.loadReminders())
    val reminders: StateFlow<List<MessageReminder>> = _reminders.asStateFlow()

    private val _quickReplies = MutableStateFlow(storage.loadQuickReplies())
    val quickReplies: StateFlow<List<QuickReplyTemplate>> = _quickReplies.asStateFlow()

    private val _consumedViewOnceIds = MutableStateFlow(storage.loadConsumedViewOnceIds())
    val consumedViewOnceIds: StateFlow<Set<String>> = _consumedViewOnceIds.asStateFlow()

    private val _aiMessages = MutableStateFlow<List<AiChatMessage>>(emptyList())
    val aiMessages: StateFlow<List<AiChatMessage>> = _aiMessages.asStateFlow()

    private val _aiBusy = MutableStateFlow(false)
    val aiBusy: StateFlow<Boolean> = _aiBusy.asStateFlow()

    private var activeOpenChatId: String? = null
    private var activeRealtimeJob: Job? = null
    private var typingClearJob: Job? = null
    private var globalInboxRealtimeJob: Job? = null
    private var periodicAutoSyncJob: Job? = null

    init {
        viewModelScope.launch {
            val loaded = storage.loadState()
            _state.value = pruneExpiredMessages(loaded)
            _hydrated.value = true
            runCatching { storage.getOrCreateE2eeIdentity() }
            if (_cloudSignedIn.value) {
                startGlobalCloudAutoSync()
                publishLocalE2eeBundle()
            }
            syncWorkManagerScheduler()
        }
    }

    private fun syncWorkManagerScheduler() {
        val nextMsgAt = _scheduledMessages.value.minOfOrNull { it.scheduledForMs }
        val nextRemAt = _reminders.value.filterNot { it.dismissed }.minOfOrNull { it.remindAtMs }
        val nextTrigger = listOfNotNull(nextMsgAt, nextRemAt).minOrNull()
        if (nextTrigger != null) {
            RebornSchedulerWorker.scheduleNext(getApplication(), nextTrigger)
        } else {
            RebornSchedulerWorker.cancelAll(getApplication())
        }
    }

    fun startGlobalCloudAutoSync() {
        if (!_cloudSignedIn.value || storage.loadCloudSession() == null) return
        syncCloudInbox(silent = false)
        syncCloudSocial()
        refreshIncomingCallWatcher()

        if (globalInboxRealtimeJob?.isActive != true) {
            globalInboxRealtimeJob = viewModelScope.launch {
                cloud.subscribeGlobalInboxEvents().collect { event ->
                    when (event) {
                        is GlobalRealtimeEvent.NewMessage -> {
                            val exists = _state.value.chats.any { it.id == event.conversationId }
                            if (!exists) {
                                syncCloudInbox(silent = true)
                            } else {
                                val decoded = decryptIncomingIfE2ee(event.conversationId, event.message)
                                val isOpenNow = activeOpenChatId == event.conversationId
                                updateAndPersist { current ->
                                    current.copy(
                                        chats = current.chats.map { chat ->
                                            if (chat.id != event.conversationId) chat
                                            else {
                                                if (chat.messages.any { it.id == decoded.id }) chat
                                                else {
                                                    val merged = (chat.messages + decoded).sortedBy { it.createdAtMs }
                                                    chat.copy(
                                                        messages = merged,
                                                        lastMessage = decoded.text,
                                                        updatedAtLabel = decoded.createdAtLabel,
                                                        unreadCount = if (!decoded.fromMe && !isOpenNow) chat.unreadCount + 1 else chat.unreadCount,
                                                    )
                                                }
                                            }
                                        },
                                    )
                                }
                            }
                        }
                        GlobalRealtimeEvent.MembershipChanged -> {
                            syncCloudInbox(silent = true)
                        }
                    }
                }
            }
        }

        if (periodicAutoSyncJob?.isActive != true) {
            periodicAutoSyncJob = viewModelScope.launch {
                while (true) {
                    kotlinx.coroutines.delay(15_000L)
                    if (!_cloudSignedIn.value || storage.loadCloudSession() == null) break
                    syncCloudInbox(silent = true)
                    if (pendingOutboxCount.value > 0) {
                        retryOfflineOutbox()
                    }
                    refreshIncomingCallWatcher()
                }
            }
        }
    }

    fun onAppResumed() {
        _scheduledMessages.value = storage.loadScheduledMessages()
        _reminders.value = storage.loadReminders()
        syncWorkManagerScheduler()
        if (_cloudSignedIn.value && storage.loadCloudSession() != null) {
            startGlobalCloudAutoSync()
        }
    }

    private fun stopGlobalCloudAutoSync() {
        globalInboxRealtimeJob?.cancel()
        globalInboxRealtimeJob = null
        periodicAutoSyncJob?.cancel()
        periodicAutoSyncJob = null
        callEngine.stopWatchingIncomingCalls()
    }

    private fun refreshIncomingCallWatcher() {
        if (!_cloudSignedIn.value) return
        val cloudIds = _state.value.chats.mapNotNull { c -> c.id.takeIf { isUuid(it) } }.toSet()
        callEngine.watchIncomingCalls(cloudIds)
    }

    fun recordScreenshotAttempt() {
        val roast = screenshotRoastEngine.recordAttempt()
        if (roast != null) {
            _activeScreenshotRoast.value = roast
        }
    }

    fun previewScreenshotRoast() {
        _activeScreenshotRoast.value = screenshotRoastEngine.previewRandomRoast()
    }

    fun dismissScreenshotRoast() {
        _activeScreenshotRoast.value = null
    }

    private fun updateAndPersist(transform: (SirajState) -> SirajState) {
        val next = transform(_state.value)
        _state.value = next
        viewModelScope.launch { storage.saveState(next) }
    }

    fun completeOnboardingStandalone(name: String, handle: String) {
        val cleanName = name.trim().ifBlank { "مستخدم سراج" }
        val cleanId = handle.trim().trimStart('@').lowercase(Locale.ROOT)
            .replace(Regex("[^a-z0-9._-]"), "")
            .ifBlank { "siraj.user" }
        updateAndPersist {
            it.copy(
                profile = it.profile.copy(
                    name = cleanName,
                    sirajId = cleanId,
                    onboarded = true,
                ),
            )
        }
    }

    fun setThemeMode(mode: AppThemeMode) {
        updateAndPersist { it.copy(themeMode = mode) }
    }

    fun setAccentPreset(preset: SirajAccentPreset) {
        updateAndPersist { it.copy(accentPreset = preset) }
    }

    fun setLanguage(language: AppLanguage) {
        updateAndPersist { it.copy(language = language) }
    }

    fun setScreenshotProtection(enabled: Boolean) {
        updateAndPersist { it.copy(screenshotProtectionEnabled = enabled) }
    }

    fun submitDeepLink(rawUri: String) {
        val parsed = QrCodeUtils.parseInvite(rawUri)
        if (parsed !is ParsedSirajInvite.Invalid) {
            _pendingDeepLink.value = parsed
        }
    }

    fun consumeDeepLink() {
        _pendingDeepLink.value = null
    }

    fun recordVaultUnlockSuccess() {
        val snap = vaultLockout.recordSuccess()
        storage.saveLockoutSnapshot(snap)
    }

    fun recordVaultUnlockFailure(): VaultPinLockout.Status {
        val status = vaultLockout.recordFailure()
        storage.saveLockoutSnapshot(vaultLockout.snapshot())
        return status
    }

    fun setReadReceipts(enabled: Boolean) {
        updateAndPersist { it.copy(readReceipts = enabled) }
    }

    fun setNotificationsEnabled(enabled: Boolean) {
        updateAndPersist { it.copy(notificationsEnabled = enabled) }
    }

    fun updateProfile(name: String, sirajId: String) {
        val cleanName = name.trim()
        val cleanId = sirajId.trim().trimStart('@').lowercase(Locale.ROOT)
        if (cleanName.length < 2 || cleanId.length < 2) return
        updateAndPersist {
            it.copy(
                profile = it.profile.copy(
                    name = cleanName,
                    sirajId = cleanId,
                    onboarded = true,
                ),
            )
        }
        if (_cloudSignedIn.value) {
            viewModelScope.launch {
                runCatching { cloud.upsertMyProfile(cleanId, cleanName) }
            }
        }
    }

    fun applyCloudSignedIn(email: String, displayName: String?, sirajId: String?) {
        _cloudSignedIn.value = true
        updateAndPersist { s ->
            val resolvedName = displayName?.takeIf { it.isNotBlank() }
                ?: s.profile.name.ifBlank { email.substringBefore('@') }
            val resolvedId = sirajId?.takeIf { it.isNotBlank() }
                ?: s.profile.sirajId.ifBlank {
                    resolvedName.lowercase(Locale.ROOT).replace(Regex("[^a-z0-9._-]"), "").ifBlank { "siraj" }
                }
            s.copy(
                profile = s.profile.copy(
                    name = resolvedName,
                    sirajId = resolvedId,
                    email = email,
                    onboarded = true,
                ),
            )
        }
        startGlobalCloudAutoSync()
        registerAndRefreshDevices()
        publishLocalE2eeBundle()
    }

    fun publishLocalE2eeBundle() {
        if (!_cloudSignedIn.value) return
        viewModelScope.launch {
            val bundle = runCatching { storage.getOrCreateE2eeIdentity().toPublicBundle() }.getOrNull() ?: return@launch
            _e2eePublished.value = runCatching { cloud.publishE2eeBundle(bundle) }.getOrDefault(false)
        }
    }

    fun localIdentityShortFingerprint(): String {
        val id = storage.getOrCreateE2eeIdentity()
        val info = SirajSafetyNumber.compute(
            localHandle = _state.value.profile.sirajId.ifBlank { id.deviceId },
            localIdentityPubB64 = id.identityDhPubB64,
            peerHandle = _state.value.profile.sirajId.ifBlank { id.deviceId },
            peerIdentityPubB64 = id.identityDhPubB64,
        )
        return info.groups.take(4).joinToString(" ")
    }

    suspend fun loadSafetyNumberForChat(chatId: String): SafetyNumberInfo? {
        val chat = _state.value.chats.find { it.id == chatId } ?: return null
        val localId = storage.getOrCreateE2eeIdentity()
        val normPeer = normalizeSirajHandle(chat.handle).ifBlank { chat.handle }
        val peerBundle = peerBundleCache[normPeer]
            ?: (if (_cloudSignedIn.value) runCatching { cloud.claimPeerE2eeBundle(normPeer) }.getOrNull() else null)
                ?.also { peerBundleCache[normPeer] = it }
        val peerPub = peerBundle?.identityDhPubB64 ?: return null
        val prevVerified = storage.getVerifiedSafetyNumber(normPeer)
        return SirajSafetyNumber.compute(
            localHandle = _state.value.profile.sirajId.ifBlank { localId.deviceId },
            localIdentityPubB64 = localId.identityDhPubB64,
            peerHandle = normPeer,
            peerIdentityPubB64 = peerPub,
            previouslyVerifiedFormatted = prevVerified,
        )
    }

    fun markPeerSafetyNumberVerified(peerHandle: String, formatted60Digits: String) {
        val norm = normalizeSirajHandle(peerHandle).ifBlank { peerHandle }
        storage.saveVerifiedSafetyNumber(norm, formatted60Digits)
        updateAndPersist { current ->
            current.copy(
                chats = current.chats.map { c ->
                    if (normalizeSirajHandle(c.handle) == norm) c.copy(verified = true) else c
                },
            )
        }
    }

    private fun decryptIncomingIfE2ee(chatId: String, msg: ChatMessage): ChatMessage {
        val afterDecrypt = if (!SirajE2eeProtocol.isE2eeWirePayload(msg.text)) {
            msg
        } else if (msg.fromMe) {
            val existingLocal = _state.value.chats.find { it.id == chatId }
                ?.messages?.find { it.id == msg.id }
            if (existingLocal != null && !SirajE2eeProtocol.isE2eeWirePayload(existingLocal.text)) {
                msg.copy(text = existingLocal.text, attachment = existingLocal.attachment)
            } else {
                msg.copy(text = "🔐 رسالة مشفرة مرسلة من جهازك")
            }
        } else {
            val localIdentity = storage.getOrCreateE2eeIdentity()
            val plaintext = runCatching {
                val res = SirajE2eeProtocol.decryptMessageWithMeta(
                    wirePayload = msg.text,
                    recipientIdentity = localIdentity,
                    conversationId = chatId,
                    replayGuard = e2eeReplayTracker,
                )
                // C-04 fix: delete consumed OPK private key immediately after successful decryption
                res.consumedOpkId?.let { opkId ->
                    runCatching { storage.consumeE2eeOneTimePreKey(opkId) }
                }
                res.plaintext
            }.getOrElse {
                "🔒 رسالة مشفرة (تعذر فك التشفير على هذا الجهاز)"
            }
            msg.copy(text = plaintext)
        }
        val (displayText, decodedAttachment) = SirajMediaWireCodec.decode(afterDecrypt.text)
        return if (decodedAttachment != null) {
            afterDecrypt.copy(text = displayText, attachment = afterDecrypt.attachment ?: decodedAttachment)
        } else {
            afterDecrypt
        }
    }

    fun sendUriAttachment(
        chatId: String,
        uri: Uri,
        forcedType: MediaAttachmentType? = null,
        caption: String = "",
    ) {
        viewModelScope.launch {
            val attachment = mediaEngine.importUriAttachment(uri, forcedType).getOrNull() ?: return@launch
            sendPreparedAttachment(chatId, attachment, caption)
        }
    }

    fun sendPreparedAttachment(
        chatId: String,
        attachment: MediaAttachment,
        caption: String = "",
    ) {
        val now = System.currentTimeMillis()
        val timeLabel = SimpleDateFormat("HH:mm", Locale.US).format(Date(now))
        val targetChat = _state.value.chats.find { it.id == chatId }
        val expiresAt = targetChat?.disappearingSeconds?.let { now + it * 1000L }
        val displayLabel = caption.trim().ifBlank {
            when (attachment.type) {
                MediaAttachmentType.IMAGE -> "📷 ${attachment.fileName}"
                MediaAttachmentType.AUDIO -> "🎙️ رسالة صوتية (${attachment.durationSec}ث)"
                MediaAttachmentType.VIDEO -> "🎬 ${attachment.fileName}"
                MediaAttachmentType.FILE -> "📎 ${attachment.fileName}"
            }
        }
        val localId = "media-$now-${(1000..9999).random()}"
        val optimistic = ChatMessage(
            id = localId,
            fromMe = true,
            text = displayLabel,
            createdAtLabel = timeLabel,
            createdAtMs = now,
            expiresAtMs = expiresAt,
            deliveryStatus = if (isUuid(chatId) && _cloudSignedIn.value) MessageDeliveryStatus.PENDING else MessageDeliveryStatus.SENT,
            attachment = attachment,
        )
        updateAndPersist { current ->
            current.copy(
                chats = current.chats.map { c ->
                    if (c.id != chatId) c
                    else c.copy(
                        messages = c.messages + optimistic,
                        lastMessage = displayLabel,
                        updatedAtLabel = timeLabel,
                        unreadCount = 0,
                    )
                },
            )
        }

        if (isUuid(chatId) && _cloudSignedIn.value) {
            viewModelScope.launch {
                val localFile = attachment.localPath?.let { java.io.File(it) }
                val isDirectChat = targetChat?.isGroup != true
                val peerHandle = targetChat?.handle?.let { normalizeSirajHandle(it) }.orEmpty()

                val peerBundle = if (isDirectChat && peerHandle.isNotBlank()) {
                    resolvePeerBundleForEncrypt(peerHandle)
                } else null

                // C-01 + C-03 fix: for 1:1 chats, refuse plaintext fallback if peer E2EE bundle is unavailable
                if (isDirectChat && peerHandle.isNotBlank() && peerBundle == null) {
                    markMessageFailed(chatId, localId)
                    return@launch
                }

                // C-01 fix: encrypt attachment bytes client-side (AES-256-GCM + SHA-256) before uploading to siraj-media
                var mediaKeyB64: String? = null
                var mediaSha256B64: String? = null
                val uploadedUrl = if (localFile != null && localFile.exists()) {
                    if (isDirectChat && peerBundle != null) {
                        val encBlob = runCatching {
                            SirajMediaCipher.encryptBytes(localFile.readBytes(), chatId.toByteArray(Charsets.UTF_8))
                        }.getOrNull()
                        if (encBlob == null) {
                            markMessageFailed(chatId, localId)
                            return@launch
                        }
                        mediaKeyB64 = encBlob.keyB64
                        mediaSha256B64 = encBlob.sha256B64
                        val tmpEnc = java.io.File(getApplication<Application>().cacheDir, "enc_${localId}.bin")
                        try {
                            tmpEnc.writeBytes(encBlob.ciphertext)
                            runCatching {
                                cloud.uploadMediaAttachment(chatId, tmpEnc, "application/octet-stream")
                            }.getOrNull()
                        } finally {
                            tmpEnc.delete()
                        }
                    } else {
                        runCatching {
                            cloud.uploadMediaAttachment(chatId, localFile, attachment.mimeType)
                        }.getOrNull()
                    }
                } else null

                val finalAttachment = attachment.copy(
                    remoteUrl = uploadedUrl,
                    mediaKeyB64 = mediaKeyB64,
                    mediaSha256B64 = mediaSha256B64,
                )
                val rawMediaWire = SirajMediaWireCodec.encode(finalAttachment, caption.trim())

                val wireBody = if (isDirectChat && peerHandle.isNotBlank()) {
                    val encrypted = encryptDirectOrNull(chatId, peerHandle, peerBundle!!, rawMediaWire)
                    if (encrypted == null) {
                        markMessageFailed(chatId, localId)
                        return@launch
                    }
                    encrypted
                } else rawMediaWire

                val remoteMsg = cloud.sendMessage(chatId, wireBody).getOrNull()
                if (remoteMsg != null) {
                    updateAndPersist { current ->
                        current.copy(
                            chats = current.chats.map { c ->
                                if (c.id != chatId) c
                                else c.copy(
                                    messages = c.messages.map { m ->
                                        if (m.id == localId) {
                                            remoteMsg.copy(
                                                text = displayLabel,
                                                deliveryStatus = MessageDeliveryStatus.SENT,
                                                clientMsgId = localId,
                                                attachment = finalAttachment,
                                            )
                                        } else m
                                    }.distinctBy { it.id },
                                )
                            },
                        )
                    }
                } else {
                    storage.enqueueOutbox(localId, chatId, wireBody, null)
                    SirajOutboxWorker.schedule(getApplication())
                }
            }
        }
    }

    fun registerAndRefreshDevices() {
        if (!_cloudSignedIn.value) return
        viewModelScope.launch {
            val modelName = listOf(Build.MANUFACTURER, Build.MODEL)
                .filter { !it.isNullOrBlank() }
                .joinToString(" ")
                .ifBlank { "Android Device" }
            runCatching { cloud.registerCurrentDevice(modelName, BuildConfig.VERSION_NAME) }
            val devices = runCatching { cloud.listMyDevices() }.getOrDefault(emptyList())
            if (devices.isNotEmpty()) {
                _registeredDevices.value = devices
            } else {
                _registeredDevices.value = listOf(
                    RegisteredDevice(
                        deviceId = storage.getOrCreateDeviceId(),
                        deviceName = modelName,
                        platform = "android",
                        appVersion = BuildConfig.VERSION_NAME,
                        lastSeenAtLabel = "الآن",
                        isCurrentDevice = true,
                    ),
                )
            }
        }
    }

    fun revokeRegisteredDevice(deviceId: String) {
        viewModelScope.launch {
            cloud.revokeDevice(deviceId)
            _registeredDevices.value = _registeredDevices.value.filterNot { it.deviceId == deviceId }
        }
    }

    fun signOutAllCloudDevices() {
        viewModelScope.launch {
            cloud.signOutAllDevices()
            _cloudSignedIn.value = false
            _registeredDevices.value = emptyList()
        }
    }

    fun deleteAccountAndWipe(onDone: () -> Unit) {
        viewModelScope.launch {
            if (_cloudSignedIn.value) {
                runCatching { cloud.deleteMyAccountData() }
            }
            emergencyWipeAll(onDone)
        }
    }

    fun signOutCloud() {
        viewModelScope.launch {
            stopGlobalCloudAutoSync()
            cloud.signOut()
            _cloudSignedIn.value = false
        }
    }

    private fun formatCloudPreview(rawBody: String?, fallback: String): String {
        if (rawBody.isNullOrBlank()) return fallback
        if (SirajE2eeProtocol.isE2eeWirePayload(rawBody)) {
            return if (fallback.isNotBlank() && !SirajE2eeProtocol.isE2eeWirePayload(fallback)) fallback else "🔐 رسالة مشفّرة"
        }
        val (decodedText, _) = SirajMediaWireCodec.decode(rawBody)
        val pretty = RebornWireCodec.formatPreview(decodedText)
        return pretty.ifBlank { fallback }
    }

    fun syncCloudInbox(silent: Boolean = false) {
        if (storage.loadCloudSession() == null) return
        viewModelScope.launch {
            if (!silent) _syncingInbox.value = true
            try {
                val rows = cloud.listMyConversations()
                if (rows.isNotEmpty()) {
                    updateAndPersist { current ->
                        var chats = current.chats
                        for (row in rows) {
                            val handle = row.peerSirajId?.let { "@$it" } ?: "@siraj"
                            val displayName = row.peerDisplayName?.takeIf { it.isNotBlank() }
                                ?: row.peerSirajId ?: "محادثة سراج"
                            val timeLabel = SirajCloudClient.formatIsoTime(row.lastMessageAt)
                            val existing = chats.find { it.id == row.conversationId }
                            chats = if (existing != null) {
                                chats.map { c ->
                                    if (c.id == row.conversationId) {
                                        c.copy(
                                            name = displayName,
                                            handle = handle,
                                            verified = row.peerVerified,
                                            isCloud = true,
                                            lastMessage = formatCloudPreview(row.lastMessageBody, c.lastMessage),
                                            updatedAtLabel = timeLabel,
                                        )
                                    } else c
                                }
                            } else {
                                listOf(
                                    ChatThread(
                                        id = row.conversationId,
                                        name = displayName,
                                        handle = handle,
                                        avatarColorHex = 0xFF0F766EL,
                                        lastMessage = formatCloudPreview(row.lastMessageBody, "محادثة سحابية جاهزة"),
                                        updatedAtLabel = timeLabel,
                                        verified = row.peerVerified,
                                        isCloud = true,
                                    ),
                                ) + chats
                            }
                        }
                        current.copy(chats = chats)
                    }
                    refreshIncomingCallWatcher()
                }
            } finally {
                if (!silent) _syncingInbox.value = false
            }
        }
    }

    fun openSelfNotes(): String {
        val existing = _state.value.chats.find { it.id == SELF_NOTES_CHAT_ID }
        if (existing != null) return existing.id
        val notes = ChatThread(
            id = SELF_NOTES_CHAT_ID,
            name = "ملاحظاتي الخاصة",
            handle = "@notes",
            avatarColorHex = 0xFFD97706L,
            lastMessage = "مساحتك الشخصية للملاحظات والروابط على جهازك",
            updatedAtLabel = "الآن",
            verified = true,
        )
        updateAndPersist { it.copy(chats = listOf(notes) + it.chats) }
        return SELF_NOTES_CHAT_ID
    }

    suspend fun addFriendOrStartCloudChat(rawHandle: String, allowLocalFallback: Boolean = true): Result<String> {
        val normalized = normalizeSirajHandle(rawHandle)
        if (normalized.length < 3) {
            return Result.failure(IllegalArgumentException("اكتب معرّفاً صحيحاً مثل @sara أو @sara.ali"))
        }

        if (_cloudSignedIn.value) {
            val remote = cloud.startDirectChat(normalized)
            if (remote.isSuccess) {
                val match = remote.getOrThrow()
                updateAndPersist { current ->
                    val existing = current.chats.find { it.id == match.conversationId }
                    val updated = if (existing != null) {
                        current.chats.map {
                            if (it.id == match.conversationId) {
                                it.copy(
                                    name = match.peerDisplayName,
                                    handle = "@${match.peerSirajId}",
                                    verified = match.peerVerified,
                                    isCloud = true,
                                )
                            } else it
                        }
                    } else {
                        listOf(
                            ChatThread(
                                id = match.conversationId,
                                name = match.peerDisplayName,
                                handle = "@${match.peerSirajId}",
                                avatarColorHex = 0xFF0F766EL,
                                lastMessage = "متصل عبر سحابة سراج",
                                updatedAtLabel = "الآن",
                                verified = match.peerVerified,
                                isCloud = true,
                            ),
                        ) + current.chats
                    }
                    current.copy(chats = updated)
                }
                return Result.success(match.conversationId)
            } else if (!allowLocalFallback) {
                return Result.failure(remote.exceptionOrNull() ?: IllegalStateException("تعذر العثور على الحساب"))
            }
        }

        val existingLocal = _state.value.chats.find { it.handle.equals(normalized, ignoreCase = true) }
        if (existingLocal != null) return Result.success(existingLocal.id)

        val displayName = normalized.removePrefix("@")
            .replace(Regex("[._-]"), " ")
            .split(" ")
            .joinToString(" ") { part -> part.replaceFirstChar { it.uppercase() } }
        val newChat = ChatThread(
            id = "local-${System.currentTimeMillis()}",
            name = displayName,
            handle = normalized,
            avatarColorHex = 0xFF0F766EL,
            lastMessage = "محادثة محلية على جهازك",
            updatedAtLabel = "الآن",
        )
        updateAndPersist { it.copy(chats = listOf(newChat) + it.chats) }
        return Result.success(newChat.id)
    }

    fun openChatSession(chatId: String) {
        activeOpenChatId = chatId
        markChatRead(chatId)
        activeRealtimeJob?.cancel()
        _peerTypingChatId.value = null
        if (!isUuid(chatId) || !_cloudSignedIn.value) return

        activeRealtimeJob = viewModelScope.launch {
            val history = cloud.fetchMessages(chatId)
            if (history.isNotEmpty()) {
                mergeIncomingMessages(chatId, history)
            }
            cloud.subscribeConversationEvents(chatId).collect { event ->
                when (event) {
                    is RealtimeConversationEvent.MessageInserted -> {
                        mergeIncomingMessages(chatId, listOf(event.message))
                        if (!event.message.fromMe) {
                            _peerTypingChatId.value = null
                            if (_state.value.readReceipts) {
                                launch { runCatching { cloud.markConversationRead(chatId) } }
                            }
                        }
                    }
                    is RealtimeConversationEvent.MessageUpdated -> {
                        updateAndPersist { current ->
                            current.copy(
                                chats = current.chats.map { chat ->
                                    if (chat.id != chatId) chat
                                    else {
                                        val updatedMsgs = chat.messages.map { m ->
                                            if (m.id == event.message.id) {
                                                m.copy(
                                                    text = event.message.text,
                                                    editedAtMs = event.message.editedAtMs ?: System.currentTimeMillis(),
                                                )
                                            } else m
                                        }
                                        chat.copy(
                                            messages = updatedMsgs,
                                            lastMessage = updatedMsgs.lastOrNull()?.text ?: chat.lastMessage,
                                        )
                                    }
                                },
                            )
                        }
                    }
                    is RealtimeConversationEvent.MessageDeleted -> {
                        updateAndPersist { current ->
                            current.copy(
                                chats = current.chats.map { chat ->
                                    if (chat.id != chatId) chat
                                    else {
                                        val remaining = chat.messages.filterNot { it.id == event.messageId }
                                        chat.copy(
                                            messages = remaining,
                                            lastMessage = remaining.lastOrNull()?.text ?: "",
                                        )
                                    }
                                },
                            )
                        }
                    }
                    is RealtimeConversationEvent.PeerTyping -> {
                        typingClearJob?.cancel()
                        if (event.isTyping) {
                            _peerTypingChatId.value = chatId
                            typingClearJob = launch {
                                kotlinx.coroutines.delay(4_000L)
                                if (_peerTypingChatId.value == chatId) {
                                    _peerTypingChatId.value = null
                                }
                            }
                        } else if (_peerTypingChatId.value == chatId) {
                            _peerTypingChatId.value = null
                        }
                    }
                }
            }
        }
    }

    fun notifyTyping(chatId: String, isTyping: Boolean) {
        if (isUuid(chatId) && _cloudSignedIn.value) {
            cloud.sendTypingIndicator(chatId, isTyping)
        }
    }

    fun closeChatSession() {
        val closingId = activeOpenChatId
        if (closingId != null && customizationFor(closingId).vanishModeEnabled) {
            purgeVanishMessages(closingId)
        }
        activeOpenChatId = null
        activeRealtimeJob?.cancel()
        activeRealtimeJob = null
        typingClearJob?.cancel()
        _peerTypingChatId.value = null
    }

    // ---- Siraj Reborn Messenger Actions (100% Siraj-Compatible) ----

    fun customizationFor(chatId: String): RebornChatCustomization =
        _chatCustomizations.value[chatId] ?: RebornChatCustomization(chatId = chatId)

    private fun updateCustomization(chatId: String, transform: (RebornChatCustomization) -> RebornChatCustomization) {
        val current = customizationFor(chatId)
        val updated = transform(current)
        val nextMap = _chatCustomizations.value.toMutableMap().apply { put(chatId, updated) }
        _chatCustomizations.value = nextMap
        storage.saveRebornCustomizations(nextMap)
        val updatedCustom = nextMap[chatId]
        if (_cloudSignedIn.value && updatedCustom != null) {
            viewModelScope.launch { rebornSocialSync.upsertChatCustomization(chatId, updatedCustom) }
        }
    }

    fun setChatTheme(chatId: String, theme: RebornChatTheme) =
        updateCustomization(chatId) { it.copy(theme = theme) }

    fun setChatNickname(chatId: String, nickname: String) =
        updateCustomization(chatId) { it.copy(nickname = nickname.trim().take(48)) }

    fun setChatQuickReaction(chatId: String, emoji: String) =
        updateCustomization(chatId) { it.copy(quickReactionEmoji = emoji.trim().ifBlank { "👍" }) }

    fun toggleVanishMode(chatId: String) {
        val wasEnabled = customizationFor(chatId).vanishModeEnabled
        // Security hardening (C-07): disallow enabling Vanish Mode until real server/peer deletion
        // is implemented. Only allow turning OFF a previously enabled legacy local flag.
        if (!wasEnabled) return
        updateCustomization(chatId) { it.copy(vanishModeEnabled = false) }
        purgeVanishMessages(chatId)
    }

    fun purgeVanishMessages(chatId: String) {
        updateAndPersist { current ->
            current.copy(
                chats = current.chats.map { chat ->
                    if (chat.id != chatId) return@map chat
                    val remaining = chat.messages.filterNot { RebornWireCodec.isVanishMessage(it.text) }
                    chat.copy(
                        messages = remaining,
                        lastMessage = remaining.lastOrNull()?.let { RebornWireCodec.formatPreview(it.text) } ?: chat.lastMessage,
                    )
                },
            )
        }
    }

    fun postBubbleNote(text: String, moodEmoji: String = "⚡") {
        val clean = text.trim().take(80)
        if (clean.isEmpty()) return
        val profile = _state.value.profile
        val handle = normalizeSirajHandle(profile.sirajId.ifBlank { "me" })
        val now = System.currentTimeMillis()
        val note = RebornBubbleNote(
            id = "note_$now",
            authorName = profile.name.ifBlank { "أنا" },
            authorHandle = handle,
            text = clean,
            moodEmoji = moodEmoji.ifBlank { "⚡" },
            createdAtMs = now,
            expiresAtMs = now + 86_400_000L,
        )
        val next = (_bubbleNotes.value.filterNot { it.authorHandle == handle } + note)
            .filter { it.expiresAtMs > now }
            .sortedByDescending { it.createdAtMs }
        _bubbleNotes.value = next
        storage.saveBubbleNotes(next)
        if (_cloudSignedIn.value) {
            viewModelScope.launch { rebornSocialSync.publishBubbleNote(clean, moodEmoji) }
        }
    }

    fun clearMyBubbleNote() {
        val handle = normalizeSirajHandle(_state.value.profile.sirajId.ifBlank { "me" })
        val next = _bubbleNotes.value.filterNot { it.authorHandle == handle }
        _bubbleNotes.value = next
        storage.saveBubbleNotes(next)
        if (_cloudSignedIn.value) {
            viewModelScope.launch { rebornSocialSync.clearMyBubbleNotes() }
        }
    }

    fun sendEffectMessage(
        chatId: String,
        text: String,
        effect: RebornMessageEffect,
        replyTo: ReplyReference? = null,
    ) {
        // Security hardening (C-07): do not tag outgoing messages as Vanish while server/peer deletion is absent.
        val encoded = RebornWireCodec.encodeEffect(text, effect, vanish = false)
        sendMessage(chatId, encoded, replyTo = replyTo)
    }

    fun sendGiantQuickReaction(chatId: String) {
        val emoji = customizationFor(chatId).quickReactionEmoji
        val encoded = RebornWireCodec.encodeGiantReaction(emoji)
        sendMessage(chatId, encoded)
    }

    fun sendPoll(chatId: String, question: String, options: List<String>) {
        val cleanQ = question.trim()
        val cleanOpts = options.map { it.trim() }.filter { it.isNotBlank() }
        if (cleanQ.isEmpty() || cleanOpts.size < 2) return
        val pollId = "p${System.currentTimeMillis().toString(36)}"
        val encoded = RebornWireCodec.encodePoll(pollId, cleanQ, cleanOpts)
        sendMessage(chatId, encoded)
    }

    fun voteInPoll(chatId: String, pollId: String, optionIndex: Int, optionLabel: String) {
        val myHandle = _state.value.profile.sirajId
        val encoded = RebornWireCodec.encodePollVote(pollId, optionIndex, optionLabel, voterHandle = myHandle)
        sendMessage(chatId, encoded)
    }

    fun openChatBubble(chat: ChatThread): Boolean {
        val custom = customizationFor(chat.id)
        val display = custom.nickname.ifBlank { chat.name }
        val preview = RebornWireCodec.formatPreview(chat.lastMessage)
        return RebornBubbleHelper.openChatBubble(getApplication(), chat, display, preview)
    }

    fun cycleVoicePlaybackSpeed(): Float = mediaEngine.cyclePlaybackSpeed()

    // ---- Siraj Reborn v1.1 Power Actions ----

    fun toggleChatPinned(chatId: String) =
        updateCustomization(chatId) { it.copy(pinnedChat = !it.pinnedChat) }

    fun toggleChatArchived(chatId: String) =
        updateCustomization(chatId) { it.copy(archivedChat = !it.archivedChat) }

    fun scheduleMessage(
        chatId: String,
        text: String,
        delayMinutes: Int,
        effect: RebornMessageEffect = RebornMessageEffect.NONE,
    ) {
        val clean = text.trim()
        if (clean.isEmpty()) return
        val chatName = _state.value.chats.find { it.id == chatId }?.name ?: "محادثة"
        val now = System.currentTimeMillis()
        val item = ScheduledMessage(
            id = "sched_$now",
            chatId = chatId,
            chatName = chatName,
            text = clean,
            effect = effect,
            scheduledForMs = now + delayMinutes.coerceAtLeast(1) * 60_000L,
            createdAtMs = now,
        )
        val next = (_scheduledMessages.value + item).sortedBy { it.scheduledForMs }
        _scheduledMessages.value = next
        storage.saveScheduledMessages(next)
        syncWorkManagerScheduler()
    }

    fun sendScheduledNow(id: String) {
        val target = _scheduledMessages.value.find { it.id == id } ?: return
        cancelScheduledMessage(id)
        if (target.effect != RebornMessageEffect.NONE) {
            sendEffectMessage(target.chatId, target.text, target.effect)
        } else {
            sendMessage(target.chatId, target.text)
        }
    }

    fun cancelScheduledMessage(id: String) {
        val next = _scheduledMessages.value.filterNot { it.id == id }
        _scheduledMessages.value = next
        storage.saveScheduledMessages(next)
        syncWorkManagerScheduler()
    }

    fun addMessageReminder(chatId: String, messageId: String, previewText: String, delayMinutes: Int) {
        val chatName = _state.value.chats.find { it.id == chatId }?.name ?: "محادثة"
        val now = System.currentTimeMillis()
        val item = MessageReminder(
            id = "rem_$now",
            chatId = chatId,
            chatName = chatName,
            messageId = messageId,
            previewText = RebornWireCodec.formatPreview(previewText).take(100),
            remindAtMs = now + delayMinutes.coerceAtLeast(1) * 60_000L,
        )
        val next = (_reminders.value + item).sortedBy { it.remindAtMs }
        _reminders.value = next
        storage.saveReminders(next)
        syncWorkManagerScheduler()
    }

    fun dismissReminder(id: String) {
        val next = _reminders.value.filterNot { it.id == id }
        _reminders.value = next
        storage.saveReminders(next)
        syncWorkManagerScheduler()
    }

    fun addQuickReplyTemplate(shortcut: String, text: String) {
        val cleanText = text.trim()
        if (cleanText.isEmpty()) return
        val rawShort = shortcut.trim().ifBlank { "/رد" }
        val cleanShort = if (rawShort.startsWith("/")) rawShort else "/$rawShort"
        val item = QuickReplyTemplate(
            id = "qr_${System.currentTimeMillis()}",
            shortcut = cleanShort.take(20),
            text = cleanText.take(220),
        )
        val next = _quickReplies.value + item
        _quickReplies.value = next
        storage.saveQuickReplies(next)
    }

    fun deleteQuickReplyTemplate(id: String) {
        val next = _quickReplies.value.filterNot { it.id == id }
        _quickReplies.value = next
        storage.saveQuickReplies(next)
    }

    fun sendViewOnceMessage(chatId: String, secretText: String) {
        // Security hardening (C-07): View-Once sending is disabled until real server/peer deletion
        // is implemented. Existing incoming View-Once messages remain readable via RebornWireCodec.
        return
    }

    fun markViewOnceConsumed(messageId: String) {
        val next = _consumedViewOnceIds.value + messageId
        _consumedViewOnceIds.value = next
        storage.saveConsumedViewOnceIds(next)
    }

    fun sendSticker(chatId: String, sticker: RebornSticker) {
        sendMessage(chatId, RebornWireCodec.encodeSticker(sticker.packId, sticker.glyph, sticker.title))
    }

    fun sendLocationPin(chatId: String, label: String, lat: Double, lng: Double) {
        sendMessage(chatId, RebornWireCodec.encodeLocation(label, lat, lng))
    }

    fun sendContactCard(chatId: String, displayName: String, handle: String) {
        sendMessage(chatId, RebornWireCodec.encodeContactCard(displayName, handle))
    }

    fun computeLocalCacheSizeBytes(): Long {
        val ctx = getApplication<Application>()
        return ctx.cacheDir.walkBottomUp().filter { it.isFile }.sumOf { it.length() }
    }

    fun clearLocalCache(): Long {
        val ctx = getApplication<Application>()
        val freed = computeLocalCacheSizeBytes()
        runCatching { ctx.cacheDir.listFiles()?.forEach { it.deleteRecursively() } }
        return freed
    }

    private fun mergeIncomingMessages(chatId: String, incoming: List<ChatMessage>) {
        val decoded = incoming.map { decryptIncomingIfE2ee(chatId, it) }
        updateAndPersist { current ->
            val updated = current.chats.map { chat ->
                if (chat.id != chatId) return@map chat
                val existingIds = chat.messages.mapTo(HashSet()) { it.id }
                val merged = chat.messages.toMutableList()
                for (msg in decoded) {
                    if (msg.id !in existingIds) {
                        merged.add(msg)
                        existingIds.add(msg.id)
                    }
                }
                merged.sortBy { it.createdAtMs }
                val last = merged.lastOrNull()
                chat.copy(
                    messages = merged,
                    lastMessage = last?.text ?: chat.lastMessage,
                    updatedAtLabel = last?.createdAtLabel ?: chat.updatedAtLabel,
                )
            }
            current.copy(chats = updated)
        }
    }

    fun sendMessage(chatId: String, rawText: String, replyTo: ReplyReference? = null) {
        val text = rawText.trim()
        if (text.isEmpty()) return
        val now = System.currentTimeMillis()
        val timeLabel = SimpleDateFormat("HH:mm", Locale.US).format(Date(now))
        val targetChat = _state.value.chats.find { it.id == chatId }
        val expiresAt = targetChat?.disappearingSeconds?.let { now + it * 1000L }

        val localId = "msg-$now-${(1000..9999).random()}"
        val optimistic = ChatMessage(
            id = localId,
            fromMe = true,
            text = text,
            createdAtLabel = timeLabel,
            createdAtMs = now,
            replyTo = replyTo,
            expiresAtMs = expiresAt,
        )

        updateAndPersist { current ->
            val nextXp = current.profile.xp + 5
            val leveledUp = nextXp >= current.profile.xpToNext
            val nextProfile = if (leveledUp) {
                current.profile.copy(
                    level = current.profile.level + 1,
                    xp = nextXp - current.profile.xpToNext,
                    xpToNext = current.profile.xpToNext + 100,
                )
            } else {
                current.profile.copy(xp = nextXp)
            }
            current.copy(
                profile = nextProfile,
                chats = current.chats.map { chat ->
                    if (chat.id != chatId) chat
                    else chat.copy(
                        messages = chat.messages + optimistic,
                        lastMessage = text,
                        updatedAtLabel = timeLabel,
                        unreadCount = 0,
                    )
                },
            )
        }

        if (isUuid(chatId) && _cloudSignedIn.value) {
            viewModelScope.launch {
                val isDirectChat = targetChat?.isGroup != true
                val peerHandle = targetChat?.handle?.let { normalizeSirajHandle(it) }.orEmpty()
                val wireBody = if (isDirectChat && peerHandle.isNotBlank()) {
                    // C-03 fix: fail-closed on 1:1 chats — never silently downgrade to plaintext
                    val peerBundle = resolvePeerBundleForEncrypt(peerHandle)
                    val encrypted = peerBundle?.let { encryptDirectOrNull(chatId, peerHandle, it, text) }
                    if (encrypted == null) {
                        markMessageFailed(chatId, localId)
                        return@launch
                    }
                    encrypted
                } else text

                val res = cloud.sendMessage(chatId, wireBody)
                val remoteMsg = res.getOrNull()
                if (remoteMsg != null) {
                    storage.removeOutbox(localId)
                    updateAndPersist { current ->
                        current.copy(
                            chats = current.chats.map { chat ->
                                if (chat.id != chatId) chat
                                else {
                                    // Deduplicate cleanly in case Realtime WebSocket already inserted remoteMsg.id
                                    val reconciled = chat.messages.map { m ->
                                        if (m.id == localId) {
                                            remoteMsg.copy(
                                                text = text,
                                                replyTo = replyTo,
                                                deliveryStatus = MessageDeliveryStatus.SENT,
                                                clientMsgId = localId,
                                            )
                                        } else m
                                    }.distinctBy { it.id }
                                    chat.copy(messages = reconciled)
                                }
                            },
                        )
                    }
                } else {
                    // Enqueue in durable Room outbox & schedule WorkManager background retry
                    storage.enqueueOutbox(
                        clientMsgId = localId,
                        conversationId = chatId,
                        body = wireBody,
                        replyToId = replyTo?.id,
                    )
                    SirajOutboxWorker.schedule(getApplication())
                    updateAndPersist { current ->
                        current.copy(
                            chats = current.chats.map { chat ->
                                if (chat.id != chatId) chat
                                else chat.copy(
                                    messages = chat.messages.map { m ->
                                        if (m.id == localId) m.copy(deliveryStatus = MessageDeliveryStatus.PENDING) else m
                                    },
                                )
                            },
                        )
                    }
                }
            }
        }
    }

    fun saveDraft(chatId: String, draft: String) {
        val currentDraft = _state.value.chats.find { it.id == chatId }?.draftText ?: return
        if (currentDraft == draft) return
        updateAndPersist { current ->
            current.copy(
                chats = current.chats.map { chat ->
                    if (chat.id == chatId) chat.copy(draftText = draft) else chat
                },
            )
        }
    }

    fun editMessage(chatId: String, messageId: String, newRawText: String) {
        val newText = newRawText.trim()
        if (newText.isEmpty()) return
        val now = System.currentTimeMillis()
        updateAndPersist { current ->
            current.copy(
                chats = current.chats.map { chat ->
                    if (chat.id != chatId) chat
                    else {
                        val updatedMsgs = chat.messages.map { m ->
                            if (m.id == messageId && m.fromMe) m.copy(text = newText, editedAtMs = now) else m
                        }
                        chat.copy(
                            messages = updatedMsgs,
                            lastMessage = updatedMsgs.lastOrNull()?.text ?: chat.lastMessage,
                        )
                    }
                },
            )
        }
        if (isUuid(chatId) && isUuid(messageId) && _cloudSignedIn.value) {
            val targetChat = _state.value.chats.find { it.id == chatId }
            val isDirectChat = targetChat?.isGroup != true
            val peerHandle = targetChat?.handle?.let { normalizeSirajHandle(it) }.orEmpty()
            viewModelScope.launch {
                val wireEdit = if (isDirectChat && peerHandle.isNotBlank()) {
                    // C-03 fix: encrypt edited message for 1:1 chats; never send plaintext edit
                    val peerBundle = resolvePeerBundleForEncrypt(peerHandle)
                    peerBundle?.let { encryptDirectOrNull(chatId, peerHandle, it, newText) } ?: return@launch
                } else newText
                runCatching { cloud.editMessage(messageId, wireEdit) }
            }
        }
    }

    private suspend fun resolvePeerBundleForEncrypt(peerHandle: String): E2eePublicKeyBundle? {
        val cached = peerBundleCache[peerHandle]
        if (cached != null && SirajE2eeProtocol.verifyPeerBundleSignature(cached)) return cached
        val claimed = runCatching { cloud.claimPeerE2eeBundle(peerHandle) }.getOrNull() ?: return null
        if (!SirajE2eeProtocol.verifyPeerBundleSignature(claimed)) return null
        peerBundleCache[peerHandle] = claimed
        return claimed
    }

    private fun encryptDirectOrNull(
        chatId: String,
        peerHandle: String,
        peerBundle: E2eePublicKeyBundle,
        plaintext: String,
    ): String? {
        val chainIdx = storage.nextE2eeChainIndex(chatId)
        val encrypted = runCatching {
            SirajE2eeProtocol.encryptMessage(
                plaintext = plaintext,
                senderIdentity = storage.getOrCreateE2eeIdentity(),
                recipientBundle = peerBundle,
                conversationId = chatId,
                chainIndex = chainIdx,
            )
        }.getOrNull() ?: return null
        // C-04 fix: strip used OPK from cached peer bundle so the sender never reuses the same OPK
        if (peerBundle.oneTimePreKeys.isNotEmpty()) {
            peerBundleCache[peerHandle] = peerBundle.copy(oneTimePreKeys = emptyList())
        }
        return encrypted
    }

    private fun markMessageFailed(chatId: String, localId: String) {
        updateAndPersist { current ->
            current.copy(
                chats = current.chats.map { chat ->
                    if (chat.id != chatId) chat
                    else chat.copy(
                        messages = chat.messages.map { m ->
                            if (m.id == localId) m.copy(deliveryStatus = MessageDeliveryStatus.FAILED) else m
                        },
                    )
                },
            )
        }
    }

    fun deleteMessage(chatId: String, messageId: String) {
        updateAndPersist { current ->
            current.copy(
                chats = current.chats.map { chat ->
                    if (chat.id != chatId) chat
                    else {
                        val remaining = chat.messages.filterNot { it.id == messageId }
                        chat.copy(
                            messages = remaining,
                            lastMessage = remaining.lastOrNull()?.text ?: "",
                        )
                    }
                },
            )
        }
        if (isUuid(chatId) && isUuid(messageId) && _cloudSignedIn.value) {
            viewModelScope.launch {
                runCatching { cloud.deleteMessage(messageId) }
            }
        }
    }

    fun forwardMessage(fromChatId: String, messageId: String, targetChatId: String) {
        val sourceMsg = _state.value.chats
            .find { it.id == fromChatId }
            ?.messages
            ?.find { it.id == messageId }
            ?: return
        sendMessage(targetChatId, sourceMsg.text)
    }

    fun retryOfflineOutbox() {
        if (!_cloudSignedIn.value) return
        viewModelScope.launch {
            val pending = storage.pendingOutbox()
            for (item in pending) {
                val res = cloud.sendMessage(item.conversationId, item.body)
                val remoteMsg = res.getOrNull()
                if (remoteMsg != null) {
                    storage.removeOutbox(item.clientMsgId)
                    updateAndPersist { current ->
                        current.copy(
                            chats = current.chats.map { chat ->
                                if (chat.id != item.conversationId) chat
                                else {
                                    val reconciled = chat.messages.map { m ->
                                        if (m.id == item.clientMsgId || m.clientMsgId == item.clientMsgId) {
                                            remoteMsg.copy(
                                                replyTo = m.replyTo,
                                                deliveryStatus = MessageDeliveryStatus.SENT,
                                                clientMsgId = item.clientMsgId,
                                            )
                                        } else m
                                    }.distinctBy { it.id }
                                    chat.copy(messages = reconciled)
                                }
                            },
                        )
                    }
                } else {
                    storage.recordOutboxFailure(item.clientMsgId, res.exceptionOrNull()?.message)
                }
            }
        }
    }

    fun toggleReaction(chatId: String, messageId: String, emoji: String) {
        var added = true
        updateAndPersist { current ->
            current.copy(
                chats = current.chats.map { chat ->
                    if (chat.id != chatId) chat
                    else chat.copy(
                        messages = chat.messages.map { msg ->
                            if (msg.id != messageId) msg
                            else {
                                added = emoji !in msg.reactions
                                val next = if (added) msg.reactions + emoji else msg.reactions - emoji
                                msg.copy(reactions = next)
                            }
                        },
                    )
                },
            )
        }
        if (isUuid(chatId) && isUuid(messageId) && _cloudSignedIn.value) {
            viewModelScope.launch {
                runCatching { cloud.toggleReaction(messageId, emoji, added) }
            }
        }
    }

    fun toggleMessagePinned(chatId: String, messageId: String) {
        updateAndPersist { current ->
            current.copy(
                chats = current.chats.map { chat ->
                    if (chat.id != chatId) chat
                    else chat.copy(
                        messages = chat.messages.map { m ->
                            if (m.id == messageId) m.copy(pinned = !m.pinned) else m
                        },
                    )
                },
            )
        }
    }

    fun toggleMessageSaved(chatId: String, messageId: String) {
        updateAndPersist { current ->
            current.copy(
                chats = current.chats.map { chat ->
                    if (chat.id != chatId) chat
                    else chat.copy(
                        messages = chat.messages.map { m ->
                            if (m.id == messageId) m.copy(saved = !m.saved) else m
                        },
                    )
                },
            )
        }
    }

    fun setChatMuted(chatId: String, muted: Boolean) {
        updateAndPersist { s ->
            s.copy(chats = s.chats.map { if (it.id == chatId) it.copy(muted = muted) else it })
        }
    }

    fun setChatHidden(chatId: String, hidden: Boolean) {
        updateAndPersist { s ->
            s.copy(chats = s.chats.map { if (it.id == chatId) it.copy(hidden = hidden) else it })
        }
    }

    fun setChatDisappearing24h(chatId: String, enabled: Boolean) {
        updateAndPersist { s ->
            s.copy(
                chats = s.chats.map {
                    if (it.id == chatId) it.copy(disappearingSeconds = if (enabled) 86_400L else null) else it
                },
            )
        }
    }

    fun markChatRead(chatId: String) {
        updateAndPersist { s ->
            s.copy(chats = s.chats.map { if (it.id == chatId) it.copy(unreadCount = 0) else it })
        }
        if (isUuid(chatId) && _cloudSignedIn.value && _state.value.readReceipts) {
            viewModelScope.launch {
                runCatching { cloud.markConversationRead(chatId) }
            }
        }
    }

    fun deleteChat(chatId: String) {
        updateAndPersist { s -> s.copy(chats = s.chats.filterNot { it.id == chatId }) }
    }

    fun blockHandle(rawHandle: String): Boolean {
        val h = normalizeSirajHandle(rawHandle)
        if (h.length < 3) return false
        updateAndPersist { s ->
            if (h in s.blockedHandles) s else s.copy(blockedHandles = listOf(h) + s.blockedHandles)
        }
        if (_cloudSignedIn.value) {
            viewModelScope.launch { runCatching { cloud.syncBlockHandle(h, block = true) } }
        }
        return true
    }

    fun unblockHandle(rawHandle: String) {
        val h = normalizeSirajHandle(rawHandle)
        updateAndPersist { s -> s.copy(blockedHandles = s.blockedHandles.filterNot { it == h }) }
        if (_cloudSignedIn.value) {
            viewModelScope.launch { runCatching { cloud.syncBlockHandle(h, block = false) } }
        }
    }

    fun submitSafetyReport(rawHandle: String, reason: String): Boolean {
        val h = normalizeSirajHandle(rawHandle)
        val cleanReason = reason.trim()
        if (h.length < 3 || cleanReason.length < 3) return false
        val report = SafetyReport(
            id = "rep-${System.currentTimeMillis()}",
            targetHandle = h,
            reason = cleanReason,
            createdAtMs = System.currentTimeMillis(),
        )
        updateAndPersist { s -> s.copy(reports = (listOf(report) + s.reports).take(50)) }
        if (_cloudSignedIn.value) {
            viewModelScope.launch { runCatching { cloud.submitCloudReport(h, cleanReason) } }
        }
        return true
    }

    // ---- Milestone 9: Groups & RBAC ----

    suspend fun createGroup(
        title: String,
        description: String,
        isPublic: Boolean,
        initialMemberHandles: List<String> = emptyList(),
    ): String? {
        val cleanTitle = title.trim()
        if (cleanTitle.length < 2) return null
        val myHandle = _state.value.profile.sirajId.takeIf { it.isNotBlank() }?.let { "@$it" } ?: "@siraj"
        val myName = _state.value.profile.name.ifBlank { "مستخدم سراج" }
        val localCode = "GRP-" + java.util.UUID.randomUUID().toString().replace("-", "").take(6).uppercase(Locale.ROOT)
        val cloudResult = if (_cloudSignedIn.value) {
            runCatching { cloud.createCloudGroup(cleanTitle, description.trim(), isPublic, localCode) }.getOrNull()
        } else null

        val groupId = cloudResult?.first ?: "grp-${System.currentTimeMillis()}"
        val inviteCode = cloudResult?.second ?: localCode

        val members = buildList {
            add(GroupMember(handle = myHandle, displayName = myName, role = GroupRole.OWNER))
            initialMemberHandles.map { normalizeSirajHandle(it) }
                .filter { it.isNotBlank() && it != myHandle }
                .distinct()
                .forEach { h ->
                    add(GroupMember(handle = h, displayName = h.trimStart('@'), role = GroupRole.MEMBER))
                }
        }
        val info = SirajGroupInfo(
            groupId = groupId,
            title = cleanTitle,
            description = description.trim(),
            inviteCode = inviteCode,
            isPublic = isPublic,
            myRole = GroupRole.OWNER,
            members = members,
        )
        val groupThread = ChatThread(
            id = groupId,
            name = cleanTitle,
            handle = "#$inviteCode",
            avatarColorHex = 0xFF7C3AEDL,
            lastMessage = "تم إنشاء المجموعة (${members.size} أعضاء)",
            updatedAtLabel = "الآن",
            isCloud = cloudResult != null,
            isGroup = true,
            groupInfo = info,
        )
        updateAndPersist { current ->
            current.copy(chats = listOf(groupThread) + current.chats.filterNot { it.id == groupId })
        }
        return groupId
    }

    suspend fun joinGroupByInvite(rawCode: String): String? {
        val clean = rawCode.trim().uppercase(Locale.ROOT).removePrefix("SIRAJ://GROUP/")
        if (clean.length < 4) return null
        val existing = _state.value.chats.find { it.groupInfo?.inviteCode.equals(clean, ignoreCase = true) }
        if (existing != null) return existing.id

        val cloudJoined = if (_cloudSignedIn.value) {
            runCatching { cloud.joinCloudGroupByInvite(clean) }.getOrNull()
        } else null

        val groupId = cloudJoined?.first ?: "grp-join-$clean"
        val title = cloudJoined?.second ?: "مجموعة ($clean)"
        val desc = cloudJoined?.third.orEmpty()
        val myHandle = _state.value.profile.sirajId.takeIf { it.isNotBlank() }?.let { "@$it" } ?: "@siraj"
        val myName = _state.value.profile.name.ifBlank { "مستخدم سراج" }
        val info = SirajGroupInfo(
            groupId = groupId,
            title = title,
            description = desc,
            inviteCode = clean,
            myRole = GroupRole.MEMBER,
            members = listOf(GroupMember(handle = myHandle, displayName = myName, role = GroupRole.MEMBER)),
        )
        val thread = ChatThread(
            id = groupId,
            name = title,
            handle = "#$clean",
            avatarColorHex = 0xFF0D9488L,
            lastMessage = "انضممت عبر رمز الدعوة $clean",
            updatedAtLabel = "الآن",
            isCloud = cloudJoined != null,
            isGroup = true,
            groupInfo = info,
        )
        updateAndPersist { current ->
            current.copy(chats = listOf(thread) + current.chats.filterNot { it.id == groupId })
        }
        return groupId
    }

    fun addGroupMember(chatId: String, rawHandle: String): Boolean {
        val norm = normalizeSirajHandle(rawHandle)
        if (norm.isBlank()) return false
        val chat = _state.value.chats.find { it.id == chatId } ?: return false
        val info = chat.groupInfo ?: return false
        if (!GroupRbac.canManageMembers(info.myRole)) return false
        if (info.members.any { it.handle.equals(norm, ignoreCase = true) }) return false
        val updatedInfo = info.copy(
            members = info.members + GroupMember(handle = norm, displayName = norm.trimStart('@'), role = GroupRole.MEMBER),
        )
        updateAndPersist { current ->
            current.copy(chats = current.chats.map { if (it.id == chatId) it.copy(groupInfo = updatedInfo) else it })
        }
        return true
    }

    fun updateGroupMemberRole(chatId: String, memberHandle: String, newRole: GroupRole): Boolean {
        val chat = _state.value.chats.find { it.id == chatId } ?: return false
        val info = chat.groupInfo ?: return false
        if (!GroupRbac.canPromoteTo(info.myRole, newRole)) return false
        val updatedInfo = info.copy(
            members = info.members.map { m ->
                if (m.handle.equals(memberHandle, ignoreCase = true) && m.role != GroupRole.OWNER) {
                    m.copy(role = newRole)
                } else m
            },
        )
        updateAndPersist { current ->
            current.copy(chats = current.chats.map { if (it.id == chatId) it.copy(groupInfo = updatedInfo) else it })
        }
        return true
    }

    fun updateGroupAnnouncement(chatId: String, announcement: String): Boolean {
        val chat = _state.value.chats.find { it.id == chatId } ?: return false
        val info = chat.groupInfo ?: return false
        if (!GroupRbac.canPinAnnouncement(info.myRole)) return false
        val updatedInfo = info.copy(pinnedAnnouncement = announcement.trim())
        updateAndPersist { current ->
            current.copy(chats = current.chats.map { if (it.id == chatId) it.copy(groupInfo = updatedInfo) else it })
        }
        return true
    }

    // ---- Milestone 10: Cloud Social Feed, Comments, Stories & Follows ----

    fun syncCloudSocial() {
        if (!_cloudSignedIn.value) return
        viewModelScope.launch {
            val remotePosts = runCatching { cloud.fetchCloudSocialPosts() }.getOrDefault(emptyList())
            val remoteStories = runCatching { cloud.fetchCloudStories() }.getOrDefault(emptyList())
            val remoteCustomizations = runCatching { rebornSocialSync.fetchMyChatCustomizations() }.getOrDefault(emptyMap())
            val remoteBubbleNotes = runCatching { rebornSocialSync.fetchActiveBubbleNotes() }.getOrDefault(emptyList())
            if (remoteCustomizations.isNotEmpty()) {
                val mergedCustom = _chatCustomizations.value + remoteCustomizations
                _chatCustomizations.value = mergedCustom
                storage.saveRebornCustomizations(mergedCustom)
            }
            if (remoteBubbleNotes.isNotEmpty()) {
                val nowTs = System.currentTimeMillis()
                val byHandle = (_bubbleNotes.value + remoteBubbleNotes)
                    .filter { it.expiresAtMs > nowTs }
                    .associateBy { it.authorHandle }
                    .values
                    .sortedByDescending { it.createdAtMs }
                _bubbleNotes.value = byHandle
                storage.saveBubbleNotes(byHandle)
            }
            val now = System.currentTimeMillis()
            updateAndPersist { s ->
                val localById = s.posts.associateBy { it.id }
                val mergedPosts = (remotePosts.map { rp ->
                    val local = localById[rp.id]
                    if (local != null) rp.copy(liked = local.liked, saved = local.saved, comments = local.comments) else rp
                } + s.posts.filter { p -> remotePosts.none { it.id == p.id } })
                    .sortedByDescending { it.createdAtMs }
                    .take(100)

                val mergedStories = (remoteStories + s.stories.filter { st -> remoteStories.none { it.id == st.id } })
                    .filter { it.expiresAtMs > now }
                    .sortedByDescending { it.createdAtMs }
                    .take(40)

                s.copy(posts = mergedPosts, stories = mergedStories)
            }
        }
    }

    fun addCommunityPost(text: String, audience: PostAudience = PostAudience.PUBLIC): Boolean {
        val clean = text.trim()
        if (clean.length < 2) return false
        val profile = _state.value.profile
        val authorName = profile.name.ifBlank { "مستخدم سراج" }
        val authorHandle = if (profile.sirajId.isNotBlank()) "@${profile.sirajId}" else "@siraj"
        val post = CommunityPost(
            id = "post-${System.currentTimeMillis()}",
            authorName = authorName,
            authorHandle = authorHandle,
            text = clean,
            createdAtLabel = "الآن",
            createdAtMs = System.currentTimeMillis(),
            audience = audience,
        )
        updateAndPersist { s -> s.copy(posts = listOf(post) + s.posts) }
        if (_cloudSignedIn.value) {
            viewModelScope.launch {
                runCatching { cloud.publishCloudSocialPost(authorName, authorHandle, clean, audience) }
            }
        }
        return true
    }

    fun addPostComment(postId: String, rawText: String): Boolean {
        val clean = rawText.trim()
        if (clean.isEmpty()) return false
        val profile = _state.value.profile
        val comment = PostComment(
            id = "cmt-${System.currentTimeMillis()}",
            authorName = profile.name.ifBlank { "مستخدم سراج" },
            authorHandle = if (profile.sirajId.isNotBlank()) "@${profile.sirajId}" else "@siraj",
            text = clean,
            createdAtLabel = "الآن",
        )
        updateAndPersist { s ->
            s.copy(
                posts = s.posts.map { p ->
                    if (p.id == postId) p.copy(comments = p.comments + comment) else p
                },
            )
        }
        return true
    }

    fun publishStory(rawText: String, bgColorHex: Long = 0xFF1E3A8AL): Boolean {
        val clean = rawText.trim()
        if (clean.isEmpty()) return false
        val now = System.currentTimeMillis()
        val profile = _state.value.profile
        val authorName = profile.name.ifBlank { "مستخدم سراج" }
        val authorHandle = if (profile.sirajId.isNotBlank()) "@${profile.sirajId}" else "@siraj"
        val story = SocialStory(
            id = "story-$now",
            authorName = authorName,
            authorHandle = authorHandle,
            text = clean,
            bgColorHex = bgColorHex,
            createdAtMs = now,
            expiresAtMs = now + 86_400_000L,
        )
        updateAndPersist { s ->
            val active = s.stories.filter { it.expiresAtMs > now }
            s.copy(stories = listOf(story) + active)
        }
        if (_cloudSignedIn.value) {
            viewModelScope.launch {
                runCatching { cloud.publishCloudStory(authorName, authorHandle, clean, bgColorHex) }
            }
        }
        return true
    }

    fun markStoryViewed(storyId: String) {
        updateAndPersist { s ->
            s.copy(stories = s.stories.map { if (it.id == storyId) it.copy(viewed = true) else it })
        }
    }

    fun toggleFollowHandle(rawHandle: String) {
        val norm = normalizeSirajHandle(rawHandle)
        if (norm.isBlank()) return
        val currentlyFollowing = _state.value.followingHandles.any { it.equals(norm, ignoreCase = true) }
        updateAndPersist { s ->
            val next = if (currentlyFollowing) {
                s.followingHandles.filterNot { it.equals(norm, ignoreCase = true) }
            } else {
                (s.followingHandles + norm).distinct()
            }
            s.copy(followingHandles = next)
        }
        if (_cloudSignedIn.value) {
            viewModelScope.launch {
                runCatching { cloud.syncCloudFollow(norm, !currentlyFollowing) }
            }
        }
    }

    fun togglePostLike(postId: String) {
        updateAndPersist { s ->
            s.copy(
                posts = s.posts.map { p ->
                    if (p.id != postId) p
                    else p.copy(
                        liked = !p.liked,
                        likesCount = (p.likesCount + if (p.liked) -1 else 1).coerceAtLeast(0),
                    )
                },
            )
        }
    }

    fun togglePostSave(postId: String) {
        updateAndPersist { s ->
            s.copy(posts = s.posts.map { if (it.id == postId) it.copy(saved = !it.saved) else it })
        }
    }

    fun saveVaultPin(pin: String): Boolean {
        if (!VaultCrypto.isValidPin(pin)) return false
        storage.saveVaultPin(pin)
        _vaultConfigured.value = true
        return true
    }

    fun exportBackupJson(passphrase: String? = null): String {
        val cleanPass = passphrase?.trim().orEmpty()
        return if (cleanPass.length >= 6) {
            LocalBackupEngine.exportEncryptedJson(_state.value, cleanPass)
        } else {
            LocalBackupEngine.exportJson(_state.value)
        }
    }

    fun restoreBackupJson(rawJson: String, passphrase: String? = null): BackupParseResult {
        val res = LocalBackupEngine.importJson(rawJson, passphrase)
        if (res is BackupParseResult.Success) {
            updateAndPersist { res.state }
        }
        return res
    }

    fun saveCustomSupabase(url: String, key: String): Boolean {
        if (!url.trim().startsWith("https://") || key.trim().length < 12) return false
        return runCatching {
            storage.clearCloudSession()
            _cloudSignedIn.value = false
            storage.saveCustomSupabaseConfig(url, key)
            true
        }.getOrDefault(false)
    }

    fun resetSupabaseToDefault() {
        storage.clearCloudSession()
        _cloudSignedIn.value = false
        storage.clearCustomSupabaseConfig()
    }

    fun emergencyWipeAll(onDone: () -> Unit) {
        viewModelScope.launch {
            lanEngine.stopRoom()
            lanEngine.stopDiscovery()
            activeRealtimeJob?.cancel()
            storage.wipeAllLocalData()
            _state.value = SirajState()
            _cloudSignedIn.value = false
            _vaultConfigured.value = false
            onDone()
        }
    }

    private fun pruneExpiredMessages(state: SirajState, now: Long = System.currentTimeMillis()): SirajState {
        return state.copy(
            chats = state.chats.map { chat ->
                val remaining = chat.messages.filter { msg ->
                    val exp = msg.expiresAtMs
                    exp == null || exp > now
                }
                if (remaining.size == chat.messages.size) chat
                else chat.copy(
                    messages = remaining,
                    lastMessage = remaining.lastOrNull()?.text ?: "",
                )
            },
        )
    }

    // ---- Milestone 11 + v6.1: WebRTC Two-Way Audio/Video Calls & Incoming Ringing ----

    fun startCall(chatId: String, callType: CallType) {
        val chat = _state.value.chats.find { it.id == chatId } ?: return
        val profile = _state.value.profile
        val myName = profile.name.ifBlank { "مستخدم سراج" }
        val myHandle = if (profile.sirajId.isNotBlank()) "@${profile.sirajId}" else "@siraj"
        callEngine.startOutgoingCall(
            conversationId = chatId,
            peerName = chat.name,
            peerHandle = chat.handle,
            callerName = myName,
            callerHandle = myHandle,
            callType = callType,
            iceConfig = _state.value.iceServerConfig,
            onFinished = { entry -> appendCallLog(entry) },
        )
    }

    fun acceptIncomingCall(offer: IncomingCallOffer) {
        val profile = _state.value.profile
        val myName = profile.name.ifBlank { "مستخدم سراج" }
        val myHandle = if (profile.sirajId.isNotBlank()) "@${profile.sirajId}" else "@siraj"
        callEngine.acceptIncomingCall(
            offer = offer,
            myName = myName,
            myHandle = myHandle,
            iceConfig = _state.value.iceServerConfig,
            onFinished = { entry -> appendCallLog(entry) },
        )
    }

    fun declineIncomingCall(offer: IncomingCallOffer) {
        callEngine.declineIncomingCall(offer)
    }

    fun endActiveCall() {
        val log = callEngine.endCall(saveLog = true)
        if (log != null) appendCallLog(log)
    }

    private fun appendCallLog(entry: CallLogEntry) {
        updateAndPersist { s ->
            s.copy(callHistory = (listOf(entry) + s.callHistory).take(100))
        }
    }

    fun updateIceServerConfig(config: IceServerConfig) {
        updateAndPersist { s -> s.copy(iceServerConfig = config) }
    }

    // ---- Milestone 13: Strictly Opt-In Isolated AI Assistant ----

    fun updateAiConfig(config: AiAssistantConfig, newApiKey: String? = null) {
        if (!newApiKey.isNullOrBlank()) {
            val saved = runCatching { storage.saveAiApiKey(newApiKey) }.isSuccess
            if (!saved) return
        }
        updateAndPersist { s -> s.copy(aiConfig = config) }
    }

    fun hasStoredAiKey(): Boolean = storage.hasAiApiKey()

    fun clearAiKey() {
        storage.clearAiApiKey()
    }

    fun clearAiSession() {
        _aiMessages.value = emptyList()
    }

    suspend fun sendAiPrompt(prompt: String): Result<String> {
        val clean = prompt.trim()
        if (clean.isEmpty()) return Result.failure(IllegalArgumentException("النص فارغ"))
        val userMsg = AiChatMessage(id = "ai-u-${System.currentTimeMillis()}", fromUser = true, text = clean)
        _aiMessages.value = _aiMessages.value + userMsg
        _aiBusy.value = true
        val res = SirajAiEngine.ask(
            config = _state.value.aiConfig,
            apiKey = storage.loadAiApiKey(),
            userPrompt = clean,
        )
        _aiBusy.value = false
        res.onSuccess { reply ->
            val botMsg = AiChatMessage(id = "ai-b-${System.currentTimeMillis()}", fromUser = false, text = reply)
            _aiMessages.value = _aiMessages.value + botMsg
        }
        return res
    }

    override fun onCleared() {
        super.onCleared()
        stopGlobalCloudAutoSync()
        activeRealtimeJob?.cancel()
        lanEngine.stopRoom()
        lanEngine.stopDiscovery()
        bluetoothEngine.stop()
        mediaEngine.release()
        callEngine.endCall(saveLog = false)
    }
}
