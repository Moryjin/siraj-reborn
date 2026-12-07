package com.app.sirajmessenger.data.calls

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.media.AudioAttributes
import android.media.AudioDeviceInfo
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.media.Ringtone
import android.media.RingtoneManager
import android.os.Build
import androidx.core.content.ContextCompat
import com.app.sirajmessenger.core.security.SirajCallSignalingAuth
import com.app.sirajmessenger.data.cloud.SirajCloudClient
import com.app.sirajmessenger.data.local.SirajStorage
import com.app.sirajmessenger.data.model.CallLogEntry
import com.app.sirajmessenger.data.model.CallLogStatus
import com.app.sirajmessenger.data.model.CallType
import com.app.sirajmessenger.data.model.IceServerConfig
import com.app.sirajmessenger.data.model.isUuid
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import org.webrtc.AudioSource
import org.webrtc.AudioTrack
import org.webrtc.Camera2Enumerator
import org.webrtc.CameraVideoCapturer
import org.webrtc.DataChannel
import org.webrtc.DefaultVideoDecoderFactory
import org.webrtc.DefaultVideoEncoderFactory
import org.webrtc.EglBase
import org.webrtc.IceCandidate
import org.webrtc.MediaConstraints
import org.webrtc.MediaStream
import org.webrtc.PeerConnection
import org.webrtc.PeerConnectionFactory
import org.webrtc.RtpTransceiver
import org.webrtc.SdpObserver
import org.webrtc.SessionDescription
import org.webrtc.SurfaceTextureHelper
import org.webrtc.VideoSink
import org.webrtc.VideoSource
import org.webrtc.VideoTrack
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.TimeUnit

enum class CallPhase {
    IDLE,
    DIALING,
    NEGOTIATING,
    CONNECTED,
    RECONNECTING,
    ENDED,
}

@Serializable
data class CallSignalPayload(
    val kind: String, // "offer" | "answer" | "ice" | "decline" | "hangup"
    val senderId: String,
    val callerName: String = "",
    val callerHandle: String = "",
    val callType: String = "AUDIO",
    val sdp: String? = null,
    val candidate: String? = null,
    val sdpMid: String? = null,
    val sdpMLineIndex: Int = 0,
    // Additive C-05 Ed25519 DTLS fingerprint signature fields (null on legacy v6.1.0 peers)
    val dtlsSigB64: String? = null,
    val senderSignPubB64: String? = null,
    val sigTsMs: Long? = null,
)

data class IncomingCallOffer(
    val conversationId: String,
    val callerId: String,
    val callerName: String,
    val callerHandle: String,
    val callType: CallType,
    val sdpOffer: String,
    val signalVerified: Boolean = false,
    val receivedAtMs: Long = System.currentTimeMillis(),
)

data class ActiveCallUiState(
    val phase: CallPhase = CallPhase.IDLE,
    val conversationId: String = "",
    val peerName: String = "",
    val peerHandle: String = "",
    val callType: CallType = CallType.AUDIO,
    val muted: Boolean = false,
    val speakerOn: Boolean = false,
    val cameraEnabled: Boolean = false,
    val remoteVideoActive: Boolean = false,
    val signalVerified: Boolean = false,
    val elapsedSeconds: Int = 0,
    val statusNote: String = "",
    val error: String? = null,
)

/**
 * Milestone 11 + v6.1: Full Two-Way WebRTC Calling Engine with:
 * - Persistent multiplexed Supabase Realtime Incoming Call Ring Listener (`watchIncomingCalls`)
 * - Real OS ringtone playback (`RingtoneManager.TYPE_RINGTONE`) on incoming calls
 * - Periodic Offer re-broadcast (ring heartbeat every 2.5s) + ICE candidate buffering so peers never miss a ring or ICE
 * - Real `acceptIncomingCall` (SDP Answer + ICE exchange) & `declineIncomingCall`
 */
class SirajCallEngine(
    context: Context,
    private val cloudClient: SirajCloudClient,
) {
    private val appContext = context.applicationContext
    private val audioManager = appContext.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val http = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .pingInterval(20, TimeUnit.SECONDS)
        .build()

    private val _state = MutableStateFlow(ActiveCallUiState())
    val state: StateFlow<ActiveCallUiState> = _state.asStateFlow()

    private val _incomingCall = MutableStateFlow<IncomingCallOffer?>(null)
    val incomingCall: StateFlow<IncomingCallOffer?> = _incomingCall.asStateFlow()

    private var factoryInitialized = false
    private var eglBase: EglBase? = null
    private var peerConnectionFactory: PeerConnectionFactory? = null
    private var peerConnection: PeerConnection? = null
    private var localAudioSource: AudioSource? = null
    private var localAudioTrack: AudioTrack? = null
    private var videoCapturer: CameraVideoCapturer? = null
    private var surfaceTextureHelper: SurfaceTextureHelper? = null
    private var localVideoSource: VideoSource? = null
    private var localVideoTrack: VideoTrack? = null
    private var remoteVideoTrack: VideoTrack? = null
    private var localVideoSink: VideoSink? = null
    private var remoteVideoSink: VideoSink? = null

    fun eglContext(): EglBase.Context? = ensureEglBase()?.eglBaseContext

    private fun ensureEglBase(): EglBase? {
        if (eglBase == null) {
            eglBase = runCatching { EglBase.create() }.getOrNull()
        }
        return eglBase
    }

    fun attachLocalVideoSink(sink: VideoSink?) {
        val prev = localVideoSink
        if (prev != null && prev != sink) {
            runCatching { localVideoTrack?.removeSink(prev) }
        }
        localVideoSink = sink
        if (sink != null) {
            runCatching { localVideoTrack?.addSink(sink) }
        }
    }

    fun attachRemoteVideoSink(sink: VideoSink?) {
        val prev = remoteVideoSink
        if (prev != null && prev != sink) {
            runCatching { remoteVideoTrack?.removeSink(prev) }
        }
        remoteVideoSink = sink
        if (sink != null) {
            runCatching { remoteVideoTrack?.addSink(sink) }
        }
    }

    fun switchCamera() {
        runCatching { videoCapturer?.switchCamera(null) }
    }

    private var signalingSocket: WebSocket? = null
    private var signalingJoined = false
    private var signalingHeartbeatJob: Job? = null
    private var ringResendJob: Job? = null
    private var durationJob: Job? = null
    private var callStartedAtMs: Long = 0L
    private var isCurrentCallOutgoing: Boolean = true
    private var activeMyUserId: String = ""
    private var activeMyName: String = ""
    private var activeMyHandle: String = ""
    private var audioFocusRequest: AudioFocusRequest? = null
    private val localStorage: SirajStorage by lazy { SirajStorage(appContext) }

    // Buffered ICE candidates so candidates generated before SDP Answer / Accept are never lost
    private val pendingLocalIce = CopyOnWriteArrayList<CallSignalPayload>()
    private val pendingRemoteIce = CopyOnWriteArrayList<IceCandidate>()

    // Global incoming-call ring listener (multiplexes all user's cloud conversations over 1 WebSocket)
    private var ringSocket: WebSocket? = null
    private var ringHeartbeatJob: Job? = null
    private var ringReconnectJob: Job? = null
    private var watchedConversationIds: Set<String> = emptySet()
    private var activeRingtone: Ringtone? = null

    /**
     * Keeps a single multiplexed Realtime WebSocket subscribed to `realtime:call:{convId}` for all
     * cloud conversations so incoming calls ring immediately on any screen in the app.
     */
    @Synchronized
    fun watchIncomingCalls(conversationIds: Set<String>) {
        val valid = conversationIds.filter { isUuid(it) }.toSet()
        if (valid.isEmpty()) {
            stopWatchingIncomingCalls()
            return
        }
        if (valid == watchedConversationIds && ringSocket != null) return
        watchedConversationIds = valid
        connectRingSocket(attempt = 0)
    }

    @Synchronized
    fun stopWatchingIncomingCalls() {
        watchedConversationIds = emptySet()
        ringReconnectJob?.cancel()
        ringReconnectJob = null
        ringHeartbeatJob?.cancel()
        ringHeartbeatJob = null
        runCatching { ringSocket?.close(1000, "stop_watch") }
        ringSocket = null
        stopRingtone()
        _incomingCall.value = null
    }

    private fun connectRingSocket(attempt: Int) {
        ringReconnectJob?.cancel()
        ringHeartbeatJob?.cancel()
        runCatching { ringSocket?.close(1000, "reconnect") }
        ringSocket = null

        val session = cloudClient.currentSession() ?: return
        val convIds = watchedConversationIds
        if (convIds.isEmpty()) return

        val (baseUrl, apiKey) = cloudClient.activeEndpoint()
        val wsUrl = baseUrl.replaceFirst("https://", "wss://").replaceFirst("http://", "ws://") +
            "/realtime/v1/websocket?apikey=$apiKey&vsn=1.0.0"
        val req = Request.Builder().url(wsUrl).build()
        var refCounter = 1

        val socket = http.newWebSocket(
            req,
            object : WebSocketListener() {
                override fun onOpen(webSocket: WebSocket, response: Response) {
                    for (convId in convIds) {
                        val join = buildJsonObject {
                            put("topic", "$CALL_TOPIC_PREFIX$convId")
                            put("event", "phx_join")
                            put(
                                "payload",
                                buildJsonObject {
                                    put("access_token", session.accessToken)
                                    put("config", buildJsonObject { put("broadcast", buildJsonObject { put("self", false) }) })
                                },
                            )
                            put("ref", "ring-join-${refCounter++}")
                        }
                        webSocket.send(join.toString())
                    }
                }

                override fun onMessage(webSocket: WebSocket, text: String) {
                    val (convId, sig) = parseRealtimeCallSignalWithTopic(text, session.userId) ?: return
                    when (sig.kind) {
                        "offer" -> {
                            val sdp = sig.sdp ?: return
                            if (_state.value.phase != CallPhase.IDLE) return
                            val existing = _incomingCall.value
                            if (existing != null && existing.conversationId == convId && existing.callerId == sig.senderId) {
                                // Duplicate ring heartbeat for same incoming call; keep ringing
                                return
                            }
                            // C-05: reject any signed offer whose Ed25519 DTLS signature fails verification
                            val verified = verifyIncomingSignalSignature(convId, sig) ?: return
                            pendingRemoteIce.clear()
                            val callType = runCatching { CallType.valueOf(sig.callType) }.getOrDefault(CallType.AUDIO)
                            _incomingCall.value = IncomingCallOffer(
                                conversationId = convId,
                                callerId = sig.senderId,
                                callerName = sig.callerName.ifBlank { "مكالمة واردة" },
                                callerHandle = sig.callerHandle,
                                callType = callType,
                                sdpOffer = sdp,
                                signalVerified = verified,
                            )
                            startRingtone()
                        }
                        "ice" -> {
                            val currentIncoming = _incomingCall.value
                            if (currentIncoming != null && currentIncoming.conversationId == convId && sig.candidate != null) {
                                pendingRemoteIce.add(IceCandidate(sig.sdpMid ?: "0", sig.sdpMLineIndex, sig.candidate))
                            }
                        }
                        "hangup", "decline" -> {
                            val currentIncoming = _incomingCall.value
                            if (currentIncoming != null && currentIncoming.conversationId == convId) {
                                stopRingtone()
                                _incomingCall.value = null
                                pendingRemoteIce.clear()
                            }
                        }
                    }
                }

                override fun onFailure(webSocket: WebSocket, t: Throwable, response: Response?) {
                    if (watchedConversationIds.isEmpty()) return
                    ringHeartbeatJob?.cancel()
                    val backoffMs = (2_000L * (1L shl attempt.coerceAtMost(4))).coerceAtMost(25_000L)
                    ringReconnectJob = scope.launch {
                        delay(backoffMs)
                        if (watchedConversationIds.isNotEmpty()) {
                            connectRingSocket(attempt + 1)
                        }
                    }
                }
            },
        )

        ringSocket = socket
        ringHeartbeatJob = scope.launch {
            while (isActive) {
                delay(25_000L)
                val hb = buildJsonObject {
                    put("topic", "phoenix")
                    put("event", "heartbeat")
                    put("payload", buildJsonObject {})
                    put("ref", "ring-hb-${refCounter++}")
                }
                socket.send(hb.toString())
            }
        }
    }

    fun startOutgoingCall(
        conversationId: String,
        peerName: String,
        peerHandle: String,
        callerName: String,
        callerHandle: String,
        callType: CallType,
        iceConfig: IceServerConfig,
        onFinished: (CallLogEntry) -> Unit = {},
    ) {
        endCall(saveLog = false)
        stopRingtone()
        _incomingCall.value = null
        pendingLocalIce.clear()
        pendingRemoteIce.clear()
        callStartedAtMs = System.currentTimeMillis()
        isCurrentCallOutgoing = true
        activeMyName = callerName
        activeMyHandle = callerHandle
        val wantVideo = callType == CallType.VIDEO && hasCameraPermission()
        val effectiveType = if (wantVideo) CallType.VIDEO else CallType.AUDIO
        _state.value = ActiveCallUiState(
            phase = CallPhase.DIALING,
            conversationId = conversationId,
            peerName = peerName,
            peerHandle = peerHandle,
            callType = effectiveType,
            speakerOn = effectiveType == CallType.VIDEO,
            cameraEnabled = wantVideo,
            statusNote = "جارٍ الاتصال بـ $peerName…",
        )
        configureAudioForCall(speaker = effectiveType == CallType.VIDEO)
        SirajCallForegroundService.start(appContext, peerName)

        scope.launch {
            val myUserId = cloudClient.currentSession()?.userId ?: "local-caller"
            activeMyUserId = myUserId
            val pc = buildPeerConnection(conversationId, myUserId, callerName, callerHandle, effectiveType, iceConfig)
            if (pc == null) {
                _state.update { it.copy(phase = CallPhase.ENDED, error = "تعذر بدء المكالمة على هذا الجهاز.") }
                onFinished(buildLogEntry(CallLogStatus.FAILED))
                return@launch
            }
            peerConnection = pc
            connectActiveCallChannel(conversationId, myUserId)

            // Wait briefly for WebSocket channel join before broadcasting first Offer
            var waitLoops = 0
            while (!signalingJoined && waitLoops < 20) {
                delay(150L)
                waitLoops++
            }

            val constraints = MediaConstraints().apply {
                mandatory.add(MediaConstraints.KeyValuePair("OfferToReceiveAudio", "true"))
                mandatory.add(MediaConstraints.KeyValuePair("OfferToReceiveVideo", if (effectiveType == CallType.VIDEO) "true" else "false"))
            }
            pc.createOffer(
                object : SimpleSdpObserver() {
                    override fun onCreateSuccess(desc: SessionDescription) {
                        pc.setLocalDescription(SimpleSdpObserver(), desc)
                        val offerPayload = buildSignedSdpPayload(
                            conversationId = conversationId,
                            kind = "offer",
                            senderId = myUserId,
                            callerName = callerName,
                            callerHandle = callerHandle,
                            callType = effectiveType,
                            sdp = desc.description,
                        )
                        sendSignal(conversationId, offerPayload)
                        _state.update {
                            it.copy(
                                phase = CallPhase.NEGOTIATING,
                                statusNote = "يرنّ لدى $peerName الآن… بانتظار الرد",
                            )
                        }
                        // Ring heartbeat: re-broadcast Offer every 2.5s until peer answers/declines (up to 35s)
                        ringResendJob?.cancel()
                        ringResendJob = scope.launch {
                            repeat(14) {
                                delay(2_500L)
                                val ph = _state.value.phase
                                if (ph != CallPhase.DIALING && ph != CallPhase.NEGOTIATING) return@launch
                                sendSignal(conversationId, offerPayload)
                            }
                        }
                    }

                    override fun onCreateFailure(err: String?) {
                        _state.update { it.copy(error = "تعذر إرسال طلب المكالمة، حاول مجدداً.") }
                    }
                },
                constraints,
            )
            startDurationTicker()
        }
    }

    /**
     * Accepts an incoming ringing call: sets remote SDP Offer, generates & sends SDP Answer,
     * flushes buffered remote ICE candidates, and connects live WebRTC audio.
     */
    fun acceptIncomingCall(
        offer: IncomingCallOffer,
        myName: String,
        myHandle: String,
        iceConfig: IceServerConfig,
        onFinished: (CallLogEntry) -> Unit = {},
    ) {
        stopRingtone()
        _incomingCall.value = null
        val bufferedRemote = pendingRemoteIce.toList()
        endCall(saveLog = false)
        pendingLocalIce.clear()
        pendingRemoteIce.clear()
        callStartedAtMs = System.currentTimeMillis()
        isCurrentCallOutgoing = false
        activeMyName = myName
        activeMyHandle = myHandle

        val wantVideo = offer.callType == CallType.VIDEO && hasCameraPermission()
        val effectiveType = if (offer.callType == CallType.VIDEO) CallType.VIDEO else CallType.AUDIO
        _state.value = ActiveCallUiState(
            phase = CallPhase.NEGOTIATING,
            conversationId = offer.conversationId,
            peerName = offer.callerName,
            peerHandle = offer.callerHandle,
            callType = effectiveType,
            speakerOn = effectiveType == CallType.VIDEO,
            cameraEnabled = wantVideo,
            signalVerified = offer.signalVerified,
            statusNote = if (offer.signalVerified) {
                "جارٍ قبول المكالمة…"
            } else {
                "جارٍ قبول المكالمة (نسخة أقدم لدى الطرف الآخر)…"
            },
        )
        configureAudioForCall(speaker = effectiveType == CallType.VIDEO)
        SirajCallForegroundService.start(appContext, offer.callerName)

        scope.launch {
            val myUserId = cloudClient.currentSession()?.userId ?: "local-callee"
            activeMyUserId = myUserId
            val pc = buildPeerConnection(offer.conversationId, myUserId, myName, myHandle, if (wantVideo) CallType.VIDEO else CallType.AUDIO, iceConfig)
            if (pc == null) {
                _state.update { it.copy(phase = CallPhase.ENDED, error = "تعذر بدء المكالمة للرد.") }
                onFinished(buildLogEntry(CallLogStatus.FAILED))
                return@launch
            }
            peerConnection = pc
            connectActiveCallChannel(offer.conversationId, myUserId)

            var waitLoops = 0
            while (!signalingJoined && waitLoops < 20) {
                delay(150L)
                waitLoops++
            }

            pc.setRemoteDescription(
                object : SimpleSdpObserver() {
                    override fun onSetSuccess() {
                        for (cand in bufferedRemote) {
                            pc.addIceCandidate(cand)
                        }
                        val constraints = MediaConstraints().apply {
                            mandatory.add(MediaConstraints.KeyValuePair("OfferToReceiveAudio", "true"))
                            mandatory.add(
                                MediaConstraints.KeyValuePair(
                                    "OfferToReceiveVideo",
                                    if (effectiveType == CallType.VIDEO) "true" else "false",
                                ),
                            )
                        }
                        pc.createAnswer(
                            object : SimpleSdpObserver() {
                                override fun onCreateSuccess(desc: SessionDescription) {
                                    pc.setLocalDescription(SimpleSdpObserver(), desc)
                                    sendSignal(
                                        offer.conversationId,
                                        buildSignedSdpPayload(
                                            conversationId = offer.conversationId,
                                            kind = "answer",
                                            senderId = myUserId,
                                            callerName = myName,
                                            callerHandle = myHandle,
                                            callType = effectiveType,
                                            sdp = desc.description,
                                        ),
                                    )
                                    _state.update {
                                        it.copy(
                                            phase = CallPhase.NEGOTIATING,
                                            statusNote = "تم الرد · جارٍ إكمال الاتصال…",
                                        )
                                    }
                                }
                            },
                            constraints,
                        )
                    }
                },
                SessionDescription(SessionDescription.Type.OFFER, offer.sdpOffer),
            )
            startDurationTicker()
        }
    }

    fun declineIncomingCall(offer: IncomingCallOffer) {
        stopRingtone()
        _incomingCall.value = null
        pendingRemoteIce.clear()
        val myUserId = cloudClient.currentSession()?.userId ?: "local"
        val frame = buildSignalFrame(
            offer.conversationId,
            CallSignalPayload(kind = "decline", senderId = myUserId, callType = offer.callType.name),
        )
        ringSocket?.send(frame)
    }

    private fun buildPeerConnection(
        conversationId: String,
        myUserId: String,
        myName: String,
        myHandle: String,
        callType: CallType,
        iceConfig: IceServerConfig,
    ): PeerConnection? = runCatching {
        if (!factoryInitialized) {
            PeerConnectionFactory.initialize(
                PeerConnectionFactory.InitializationOptions.builder(appContext).createInitializationOptions(),
            )
            factoryInitialized = true
        }
        val egl = ensureEglBase()
        val factory = peerConnectionFactory ?: PeerConnectionFactory.builder().apply {
            if (egl != null) {
                setVideoEncoderFactory(DefaultVideoEncoderFactory(egl.eglBaseContext, true, true))
                setVideoDecoderFactory(DefaultVideoDecoderFactory(egl.eglBaseContext))
            }
        }.createPeerConnectionFactory().also {
            peerConnectionFactory = it
        }
        val servers = mutableListOf<PeerConnection.IceServer>()
        if (iceConfig.stunUrl.isNotBlank()) {
            servers.add(PeerConnection.IceServer.builder(iceConfig.stunUrl.trim()).createIceServer())
        }
        if (iceConfig.turnUrl.isNotBlank()) {
            val turnBuilder = PeerConnection.IceServer.builder(iceConfig.turnUrl.trim())
            if (iceConfig.turnUsername.isNotBlank()) turnBuilder.setUsername(iceConfig.turnUsername.trim())
            if (iceConfig.turnCredential.isNotBlank()) turnBuilder.setPassword(iceConfig.turnCredential)
            servers.add(turnBuilder.createIceServer())
        }
        if (servers.isEmpty()) {
            servers.add(PeerConnection.IceServer.builder("stun:stun.l.google.com:19302").createIceServer())
        }

        val rtcConfig = PeerConnection.RTCConfiguration(servers).apply {
            sdpSemantics = PeerConnection.SdpSemantics.UNIFIED_PLAN
        }
        val pc = factory.createPeerConnection(
            rtcConfig,
            object : PeerConnection.Observer {
                override fun onIceCandidate(candidate: IceCandidate) {
                    val icePayload = CallSignalPayload(
                        kind = "ice",
                        senderId = myUserId,
                        callerName = myName,
                        callerHandle = myHandle,
                        callType = callType.name,
                        candidate = candidate.sdp,
                        sdpMid = candidate.sdpMid,
                        sdpMLineIndex = candidate.sdpMLineIndex,
                    )
                    pendingLocalIce.add(icePayload)
                    sendSignal(conversationId, icePayload)
                }

                override fun onIceConnectionChange(newState: PeerConnection.IceConnectionState) {
                    when (newState) {
                        PeerConnection.IceConnectionState.CONNECTED,
                        PeerConnection.IceConnectionState.COMPLETED -> {
                            ringResendJob?.cancel()
                            _state.update { it.copy(phase = CallPhase.CONNECTED, statusNote = "متصل الآن · مكالمة مشفّرة") }
                        }
                        PeerConnection.IceConnectionState.DISCONNECTED -> {
                            _state.update { it.copy(phase = CallPhase.RECONNECTING, statusNote = "انقطع الاتصال · جارٍ إعادة المحاولة…") }
                            // H-02 fix: trigger WebRTC ICE restart on network handoffs
                            triggerIceRestart(conversationId, myUserId, myName, myHandle)
                        }
                        PeerConnection.IceConnectionState.FAILED -> {
                            _state.update { it.copy(error = "تعذر إكمال الاتصال عبر هذه الشبكة — تحقق من اتصالك بالإنترنت") }
                        }
                        else -> Unit
                    }
                }

                override fun onSignalingChange(p0: PeerConnection.SignalingState?) = Unit
                override fun onIceConnectionReceivingChange(p0: Boolean) = Unit
                override fun onIceGatheringChange(p0: PeerConnection.IceGatheringState?) = Unit
                override fun onIceCandidatesRemoved(p0: Array<out IceCandidate>?) = Unit
                override fun onAddStream(p0: MediaStream?) = Unit
                override fun onRemoveStream(p0: MediaStream?) = Unit
                override fun onDataChannel(p0: DataChannel?) = Unit
                override fun onRenegotiationNeeded() = Unit
                override fun onTrack(transceiver: RtpTransceiver?) {
                    val track = transceiver?.receiver?.track() as? VideoTrack ?: return
                    remoteVideoTrack = track
                    remoteVideoSink?.let { sink -> runCatching { track.addSink(sink) } }
                    _state.update { it.copy(remoteVideoActive = true) }
                }
            },
        ) ?: return@runCatching null

        val audioSrc = factory.createAudioSource(MediaConstraints())
        val audioTrack = factory.createAudioTrack("siraj_audio_0", audioSrc).apply { setEnabled(true) }
        localAudioSource = audioSrc
        localAudioTrack = audioTrack
        pc.addTrack(audioTrack, listOf("siraj_media_stream"))

        if (callType == CallType.VIDEO && hasCameraPermission() && egl != null) {
            runCatching {
                val capturer = createCameraCapturer()
                if (capturer != null) {
                    val helper = SurfaceTextureHelper.create("SirajCaptureThread", egl.eglBaseContext)
                    val videoSrc = factory.createVideoSource(capturer.isScreencast)
                    capturer.initialize(helper, appContext, videoSrc.capturerObserver)
                    capturer.startCapture(640, 480, 24)
                    val vTrack = factory.createVideoTrack("siraj_video_0", videoSrc).apply { setEnabled(true) }
                    localVideoSink?.let { sink -> runCatching { vTrack.addSink(sink) } }
                    videoCapturer = capturer
                    surfaceTextureHelper = helper
                    localVideoSource = videoSrc
                    localVideoTrack = vTrack
                    pc.addTrack(vTrack, listOf("siraj_media_stream"))
                } else {
                    _state.update { it.copy(cameraEnabled = false) }
                }
            }.onFailure {
                _state.update { it.copy(cameraEnabled = false) }
            }
        }
        pc
    }.getOrNull()

    private fun connectActiveCallChannel(conversationId: String, myUserId: String) {
        signalingJoined = false
        signalingHeartbeatJob?.cancel()
        runCatching { signalingSocket?.close(1000, "new_call") }
        val session = cloudClient.currentSession() ?: return
        val (baseUrl, apiKey) = cloudClient.activeEndpoint()
        val wsUrl = baseUrl.replaceFirst("https://", "wss://").replaceFirst("http://", "ws://") +
            "/realtime/v1/websocket?apikey=$apiKey&vsn=1.0.0"
        val req = Request.Builder().url(wsUrl).build()
        var refCounter = 1

        val socket = http.newWebSocket(
            req,
            object : WebSocketListener() {
                override fun onOpen(webSocket: WebSocket, response: Response) {
                    val join = buildJsonObject {
                        put("topic", "$CALL_TOPIC_PREFIX$conversationId")
                        put("event", "phx_join")
                        put(
                            "payload",
                            buildJsonObject {
                                put("access_token", session.accessToken)
                                put("config", buildJsonObject { put("broadcast", buildJsonObject { put("self", false) }) })
                            },
                        )
                        put("ref", "call-join-${refCounter++}")
                    }
                    webSocket.send(join.toString())
                    signalingJoined = true
                }

                override fun onMessage(webSocket: WebSocket, text: String) {
                    val sig = parseRealtimeCallSignal(text, myUserId) ?: return
                    handleIncomingActiveSignal(conversationId, sig)
                }
            },
        )
        signalingSocket = socket
        signalingHeartbeatJob = scope.launch {
            while (isActive) {
                delay(25_000L)
                val hb = buildJsonObject {
                    put("topic", "phoenix")
                    put("event", "heartbeat")
                    put("payload", buildJsonObject {})
                    put("ref", "call-hb-${refCounter++}")
                }
                socket.send(hb.toString())
            }
        }
    }

    private fun handleIncomingActiveSignal(conversationId: String, sig: CallSignalPayload) {
        val pc = peerConnection ?: return
        when (sig.kind) {
            "offer" -> {
                // H-02 fix: handle glare (simultaneous offers) and ICE-restart re-offers cleanly
                val sdpText = sig.sdp ?: return
                val verified = verifyIncomingSignalSignature(conversationId, sig)
                if (verified == null) {
                    _state.update { it.copy(phase = CallPhase.ENDED, error = "تعذر التحقق من أمان المكالمة — تم رفض الاتصال.") }
                    return
                }
                val isPolite = activeMyUserId < sig.senderId
                val isGlare = pc.signalingState() == PeerConnection.SignalingState.HAVE_LOCAL_OFFER
                if (isGlare && !isPolite) {
                    // Impolite peer ignores colliding offer; polite peer will accept ours
                    return
                }
                ringResendJob?.cancel()
                pc.setRemoteDescription(
                    object : SimpleSdpObserver() {
                        override fun onSetSuccess() {
                            for (remoteIce in pendingRemoteIce) {
                                pc.addIceCandidate(remoteIce)
                            }
                            pendingRemoteIce.clear()
                            val constraints = MediaConstraints().apply {
                                mandatory.add(MediaConstraints.KeyValuePair("OfferToReceiveAudio", "true"))
                                mandatory.add(MediaConstraints.KeyValuePair("OfferToReceiveVideo", "false"))
                            }
                            pc.createAnswer(
                                object : SimpleSdpObserver() {
                                    override fun onCreateSuccess(desc: SessionDescription) {
                                        pc.setLocalDescription(SimpleSdpObserver(), desc)
                                        sendSignal(
                                            conversationId,
                                            buildSignedSdpPayload(
                                                conversationId = conversationId,
                                                kind = "answer",
                                                senderId = activeMyUserId.ifBlank { "local" },
                                                callerName = activeMyName,
                                                callerHandle = activeMyHandle,
                                                callType = CallType.AUDIO,
                                                sdp = desc.description,
                                            ),
                                        )
                                    }
                                },
                                constraints,
                            )
                        }
                    },
                    SessionDescription(SessionDescription.Type.OFFER, sdpText),
                )
                _state.update { it.copy(signalVerified = verified, statusNote = "جارٍ تحسين الاتصال…") }
            }
            "answer" -> {
                ringResendJob?.cancel()
                val sdpText = sig.sdp ?: return
                val verified = verifyIncomingSignalSignature(conversationId, sig)
                if (verified == null) {
                    _state.update { it.copy(phase = CallPhase.ENDED, error = "تعذر التحقق من أمان الرد — تم إنهاء المكالمة.") }
                    return
                }
                pc.setRemoteDescription(
                    object : SimpleSdpObserver() {
                        override fun onSetSuccess() {
                            // Re-send all buffered local ICE candidates so the callee gets them immediately
                            for (ice in pendingLocalIce) {
                                sendSignal(conversationId, ice)
                            }
                            for (remoteIce in pendingRemoteIce) {
                                pc.addIceCandidate(remoteIce)
                            }
                            pendingRemoteIce.clear()
                        }
                    },
                    SessionDescription(SessionDescription.Type.ANSWER, sdpText),
                )
                _state.update {
                    it.copy(
                        signalVerified = verified,
                        statusNote = if (verified) {
                            "تم قبول المكالمة · اتصال موثّق…"
                        } else {
                            "تم قبول المكالمة · جارٍ التوصيل…"
                        },
                    )
                }
            }
            "ice" -> {
                val cand = sig.candidate ?: return
                val iceObj = IceCandidate(sig.sdpMid ?: "0", sig.sdpMLineIndex, cand)
                if (pc.remoteDescription != null) {
                    pc.addIceCandidate(iceObj)
                } else {
                    pendingRemoteIce.add(iceObj)
                }
            }
            "decline" -> {
                ringResendJob?.cancel()
                _state.update { it.copy(phase = CallPhase.ENDED, error = "رفض الطرف الآخر المكالمة.") }
            }
            "hangup" -> {
                ringResendJob?.cancel()
                _state.update { it.copy(phase = CallPhase.ENDED, statusNote = "أنهى الطرف الآخر المكالمة.") }
            }
        }
    }

    private fun sendSignal(conversationId: String, payload: CallSignalPayload) {
        val frame = buildSignalFrame(conversationId, payload)
        val sent = signalingSocket?.send(frame) == true
        if (!sent) {
            ringSocket?.send(frame)
        }
    }

    private fun buildSignalFrame(conversationId: String, payload: CallSignalPayload): String =
        buildJsonObject {
            put("topic", "$CALL_TOPIC_PREFIX$conversationId")
            put("event", "broadcast")
            put(
                "payload",
                buildJsonObject {
                    put("type", "broadcast")
                    put("event", "webrtc_signal")
                    put("payload", staticJson.parseToJsonElement(staticJson.encodeToString(payload)))
                },
            )
            put("ref", "sig-${System.currentTimeMillis()}")
        }.toString()

    fun toggleMute() {
        val next = !_state.value.muted
        localAudioTrack?.setEnabled(!next)
        runCatching { audioManager?.isMicrophoneMute = next }
        _state.update { it.copy(muted = next) }
    }

    fun toggleSpeaker() {
        val next = !_state.value.speakerOn
        applySpeakerRouting(next)
        _state.update { it.copy(speakerOn = next) }
    }

    fun toggleCamera() {
        val track = localVideoTrack
        if (track == null) {
            _state.update {
                it.copy(
                    cameraEnabled = false,
                    statusNote = "الكاميرا غير متاحة في هذه المكالمة",
                )
            }
            return
        }
        val next = !_state.value.cameraEnabled
        runCatching { track.setEnabled(next) }
        _state.update { it.copy(cameraEnabled = next) }
    }

    private fun hasCameraPermission(): Boolean =
        ContextCompat.checkSelfPermission(appContext, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED

    private fun createCameraCapturer(): CameraVideoCapturer? {
        val enumerator = Camera2Enumerator(appContext)
        val devices = enumerator.deviceNames
        val front = devices.firstOrNull { enumerator.isFrontFacing(it) }
        val chosen = front ?: devices.firstOrNull() ?: return null
        return enumerator.createCapturer(chosen, null)
    }

    fun endCall(saveLog: Boolean = true): CallLogEntry? {
        val current = _state.value
        val log = if (saveLog && current.phase != CallPhase.IDLE) {
            buildLogEntry(
                if (current.phase == CallPhase.CONNECTED || current.elapsedSeconds > 0) {
                    CallLogStatus.COMPLETED
                } else CallLogStatus.MISSED,
            )
        } else null

        if (current.conversationId.isNotBlank()) {
            val uid = cloudClient.currentSession()?.userId ?: "local"
            runCatching {
                sendSignal(current.conversationId, CallSignalPayload(kind = "hangup", senderId = uid))
            }
        }
        ringResendJob?.cancel()
        ringResendJob = null
        signalingHeartbeatJob?.cancel()
        signalingHeartbeatJob = null
        durationJob?.cancel()
        durationJob = null
        signalingJoined = false
        runCatching { signalingSocket?.close(1000, "Call ended") }
        signalingSocket = null
        runCatching { localVideoSink?.let { s -> localVideoTrack?.removeSink(s) } }
        runCatching { remoteVideoSink?.let { s -> remoteVideoTrack?.removeSink(s) } }
        runCatching { videoCapturer?.stopCapture() }
        runCatching { videoCapturer?.dispose() }
        videoCapturer = null
        runCatching { localVideoTrack?.dispose() }
        localVideoTrack = null
        remoteVideoTrack = null
        runCatching { localVideoSource?.dispose() }
        localVideoSource = null
        runCatching { surfaceTextureHelper?.dispose() }
        surfaceTextureHelper = null
        runCatching { localAudioTrack?.dispose() }
        localAudioTrack = null
        runCatching { localAudioSource?.dispose() }
        localAudioSource = null
        runCatching { peerConnection?.close() }
        runCatching { peerConnection?.dispose() }
        peerConnection = null
        pendingLocalIce.clear()
        pendingRemoteIce.clear()
        SirajCallForegroundService.stop(appContext)
        restoreAudioMode()
        _state.value = ActiveCallUiState(phase = CallPhase.IDLE)
        return log
    }

    private fun startRingtone() {
        stopRingtone()
        runCatching {
            val uri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_RINGTONE)
                ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)
            val rt = RingtoneManager.getRingtone(appContext, uri)
            activeRingtone = rt
            rt?.play()
        }
    }

    private fun stopRingtone() {
        runCatching { activeRingtone?.stop() }
        activeRingtone = null
    }

    private fun buildLogEntry(status: CallLogStatus): CallLogEntry {
        val s = _state.value
        return CallLogEntry(
            id = "call-${System.currentTimeMillis()}",
            peerName = s.peerName.ifBlank { "مكالمة سراج" },
            peerHandle = s.peerHandle,
            conversationId = s.conversationId,
            type = s.callType,
            outgoing = isCurrentCallOutgoing,
            status = status,
            durationSec = s.elapsedSeconds,
            startedAtMs = if (callStartedAtMs > 0L) callStartedAtMs else System.currentTimeMillis(),
        )
    }

    private fun buildSignedSdpPayload(
        conversationId: String,
        kind: String,
        senderId: String,
        callerName: String,
        callerHandle: String,
        callType: CallType,
        sdp: String,
    ): CallSignalPayload {
        val identity = runCatching { localStorage.getOrCreateE2eeIdentity() }.getOrNull()
        val signed = identity?.let {
            runCatching {
                SirajCallSignalingAuth.signSdpDtls(
                    conversationId = conversationId,
                    kind = kind,
                    senderId = senderId,
                    sdp = sdp,
                    identitySignPrivB64 = it.identitySignPrivB64,
                )
            }.getOrNull()
        }
        return CallSignalPayload(
            kind = kind,
            senderId = senderId,
            callerName = callerName,
            callerHandle = callerHandle,
            callType = callType.name,
            sdp = sdp,
            dtlsSigB64 = signed?.first,
            senderSignPubB64 = if (signed != null) identity?.identitySignPubB64 else null,
            sigTsMs = signed?.second,
        )
    }

    /**
     * Returns true if Ed25519 DTLS signature verified cleanly, false if unsigned (legacy peer),
     * or null if a signature was supplied and FAILED verification (must reject as potential MITM).
     */
    private fun verifyIncomingSignalSignature(conversationId: String, sig: CallSignalPayload): Boolean? {
        val sdp = sig.sdp ?: return null
        val sigB64 = sig.dtlsSigB64
        val pubB64 = sig.senderSignPubB64
        val ts = sig.sigTsMs
        if (sigB64.isNullOrBlank() && pubB64.isNullOrBlank()) {
            return false // Legacy unsigned v6.1.0 client (surfaced as warning in UI)
        }
        if (sigB64.isNullOrBlank() || pubB64.isNullOrBlank() || ts == null) {
            return null // Malformed partial signature -> reject
        }
        val ok = SirajCallSignalingAuth.verifySdpDtls(
            conversationId = conversationId,
            kind = sig.kind,
            senderId = sig.senderId,
            sdp = sdp,
            sigB64 = sigB64,
            senderSignPubB64 = pubB64,
            timestampMs = ts,
        )
        return if (ok) true else null
    }

    private fun triggerIceRestart(conversationId: String, myUserId: String, myName: String, myHandle: String) {
        val pc = peerConnection ?: return
        if (!isCurrentCallOutgoing) return
        runCatching {
            pc.restartIce()
            val constraints = MediaConstraints().apply {
                mandatory.add(MediaConstraints.KeyValuePair("IceRestart", "true"))
                mandatory.add(MediaConstraints.KeyValuePair("OfferToReceiveAudio", "true"))
                mandatory.add(MediaConstraints.KeyValuePair("OfferToReceiveVideo", "false"))
            }
            pc.createOffer(
                object : SimpleSdpObserver() {
                    override fun onCreateSuccess(desc: SessionDescription) {
                        pc.setLocalDescription(SimpleSdpObserver(), desc)
                        sendSignal(
                            conversationId,
                            buildSignedSdpPayload(
                                conversationId = conversationId,
                                kind = "offer",
                                senderId = myUserId,
                                callerName = myName,
                                callerHandle = myHandle,
                                callType = CallType.AUDIO,
                                sdp = desc.description,
                            ),
                        )
                    }
                },
                constraints,
            )
        }
    }

    private fun startDurationTicker() {
        durationJob?.cancel()
        durationJob = scope.launch {
            while (isActive) {
                delay(1000L)
                _state.update { it.copy(elapsedSeconds = it.elapsedSeconds + 1) }
            }
        }
    }

    private fun configureAudioForCall(speaker: Boolean) {
        runCatching {
            val am = audioManager ?: return
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                val attrs = AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_VOICE_COMMUNICATION)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                    .build()
                val req = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT)
                    .setAudioAttributes(attrs)
                    .build()
                audioFocusRequest = req
                am.requestAudioFocus(req)
            }
            am.mode = AudioManager.MODE_IN_COMMUNICATION
            am.isMicrophoneMute = false
            applySpeakerRouting(speaker)
        }
    }

    private fun applySpeakerRouting(speaker: Boolean) {
        runCatching {
            val am = audioManager ?: return
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                val targetType = if (speaker) {
                    AudioDeviceInfo.TYPE_BUILTIN_SPEAKER
                } else {
                    AudioDeviceInfo.TYPE_BUILTIN_EARPIECE
                }
                val device = am.availableCommunicationDevices.firstOrNull { it.type == targetType }
                if (device != null) {
                    am.setCommunicationDevice(device)
                } else if (!speaker) {
                    am.clearCommunicationDevice()
                }
            } else {
                @Suppress("DEPRECATION")
                am.isSpeakerphoneOn = speaker
            }
        }
    }

    private fun restoreAudioMode() {
        runCatching {
            val am = audioManager ?: return
            am.isMicrophoneMute = false
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                am.clearCommunicationDevice()
            } else {
                @Suppress("DEPRECATION")
                am.isSpeakerphoneOn = false
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                audioFocusRequest?.let { am.abandonAudioFocusRequest(it) }
                audioFocusRequest = null
            }
            am.mode = AudioManager.MODE_NORMAL
        }
    }

    open class SimpleSdpObserver : SdpObserver {
        override fun onCreateSuccess(desc: SessionDescription) = Unit
        override fun onSetSuccess() = Unit
        override fun onCreateFailure(err: String?) = Unit
        override fun onSetFailure(err: String?) = Unit
    }

    companion object {
        const val CALL_TOPIC_PREFIX = "realtime:call:"
        private val staticJson = Json { ignoreUnknownKeys = true; encodeDefaults = true }

        fun parseRealtimeCallSignal(rawFrame: String, myUserId: String): CallSignalPayload? =
            parseRealtimeCallSignalWithTopic(rawFrame, myUserId)?.second

        fun parseRealtimeCallSignalWithTopic(
            rawFrame: String,
            myUserId: String,
        ): Pair<String, CallSignalPayload>? = runCatching {
            val root = staticJson.parseToJsonElement(rawFrame).jsonObject
            if (root["event"]?.jsonPrimitive?.contentOrNull != "broadcast") return null
            val topic = root["topic"]?.jsonPrimitive?.contentOrNull.orEmpty()
            val convId = topic.removePrefix(CALL_TOPIC_PREFIX)
            val payload = root["payload"]?.jsonObject ?: return null
            if (payload["event"]?.jsonPrimitive?.contentOrNull != "webrtc_signal") return null
            val inner = payload["payload"]?.jsonObject ?: return null
            val signal = staticJson.decodeFromString<CallSignalPayload>(inner.toString())
            if (signal.senderId == myUserId) null else (convId to signal)
        }.getOrNull()

        fun formatCallDuration(seconds: Int): String {
            val mins = seconds / 60
            val secs = seconds % 60
            return "%02d:%02d".format(java.util.Locale.US, mins, secs)
        }
    }
}
