package com.app.sirajmessenger.data.lan

import android.content.Context
import android.net.nsd.NsdManager
import android.net.nsd.NsdServiceInfo
import com.app.sirajmessenger.core.security.SirajLanAead
import com.app.sirajmessenger.data.offline.OfflineStoreForwardQueue
import com.app.sirajmessenger.data.offline.QueuedOfflinePacket
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.BufferedReader
import java.io.BufferedWriter
import java.io.InputStreamReader
import java.io.OutputStreamWriter
import java.net.Inet4Address
import java.net.NetworkInterface
import java.net.ServerSocket
import java.net.Socket
import java.security.SecureRandom
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.CopyOnWriteArrayList

const val SIRAJ_LAN_PORT = 41234
private const val NSD_SERVICE_TYPE = "_siraj._tcp."

@Serializable
data class LanPacket(
    val type: String, // "auth" | "msg" | "system" | "error"
    val code: String? = null,
    val sender: String = "",
    val text: String = "",
    val id: String = "",
)

data class LanChatMessage(
    val id: String,
    val sender: String,
    val text: String,
    val timeLabel: String,
    val mine: Boolean,
    val system: Boolean = false,
)

data class DiscoveredLanRoom(
    val serviceName: String,
    val hostIp: String,
    val port: Int,
    val roomCode: String,
    val hostName: String,
)

enum class LanRoomMode { IDLE, HOSTING, JOINED }

data class LanRoomUiState(
    val mode: LanRoomMode = LanRoomMode.IDLE,
    val hostIp: String = "",
    val port: Int = SIRAJ_LAN_PORT,
    val roomCode: String = "",
    val guestCount: Int = 0,
    val encryptedAead: Boolean = true,
    val queuedPendingCount: Int = 0,
    val messages: List<LanChatMessage> = emptyList(),
    val discoveredRooms: List<DiscoveredLanRoom> = emptyList(),
    val error: String? = null,
)

class LanRoomEngine(context: Context) {
    private val appContext = context.applicationContext
    private val nsdManager = appContext.getSystemService(Context.NSD_SERVICE) as? NsdManager
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val json = Json { ignoreUnknownKeys = true }
    private val storeForwardQueue = OfflineStoreForwardQueue()

    private val _state = MutableStateFlow(LanRoomUiState())
    val state: StateFlow<LanRoomUiState> = _state.asStateFlow()

    private var serverSocket: ServerSocket? = null
    private var clientSocket: Socket? = null
    private var clientWriter: BufferedWriter? = null
    private val guestWriters = CopyOnWriteArrayList<Pair<String, BufferedWriter>>()
    private var activeJob: Job? = null
    private var nsdRegistrationListener: NsdManager.RegistrationListener? = null
    private var nsdDiscoveryListener: NsdManager.DiscoveryListener? = null
    private var localSenderName: String = "مستخدم سراج"

    fun startDiscovery() {
        stopDiscovery()
        val manager = nsdManager ?: return
        val listener = object : NsdManager.DiscoveryListener {
            override fun onDiscoveryStarted(regType: String) = Unit
            override fun onDiscoveryStopped(serviceType: String) = Unit
            override fun onStartDiscoveryFailed(serviceType: String, errorCode: Int) = Unit
            override fun onStopDiscoveryFailed(serviceType: String, errorCode: Int) = Unit
            override fun onServiceLost(serviceInfo: NsdServiceInfo) {
                _state.update { s ->
                    s.copy(discoveredRooms = s.discoveredRooms.filterNot { it.serviceName == serviceInfo.serviceName })
                }
            }

            override fun onServiceFound(serviceInfo: NsdServiceInfo) {
                if (!serviceInfo.serviceType.contains("_siraj")) return
                @Suppress("DEPRECATION")
                manager.resolveService(
                    serviceInfo,
                    object : NsdManager.ResolveListener {
                        override fun onResolveFailed(info: NsdServiceInfo, errorCode: Int) = Unit
                        override fun onServiceResolved(resolved: NsdServiceInfo) {
                            val ip = resolved.host?.hostAddress ?: return
                            val parts = resolved.serviceName.split("|")
                            val code = parts.getOrNull(1)?.uppercase(Locale.ROOT).orEmpty()
                            val hostName = parts.getOrNull(2).orEmpty().ifBlank { "غرفة سراج" }
                            if (code.isBlank() || ip == _state.value.hostIp && _state.value.mode == LanRoomMode.HOSTING) {
                                return
                            }
                            val found = DiscoveredLanRoom(
                                serviceName = resolved.serviceName,
                                hostIp = ip,
                                port = resolved.port,
                                roomCode = code,
                                hostName = hostName,
                            )
                            _state.update { s ->
                                val filtered = s.discoveredRooms.filterNot { it.roomCode == found.roomCode }
                                s.copy(discoveredRooms = filtered + found)
                            }
                        }
                    },
                )
            }
        }
        nsdDiscoveryListener = listener
        runCatching {
            manager.discoverServices(NSD_SERVICE_TYPE, NsdManager.PROTOCOL_DNS_SD, listener)
        }
    }

    fun stopDiscovery() {
        val listener = nsdDiscoveryListener ?: return
        nsdDiscoveryListener = null
        runCatching { nsdManager?.stopServiceDiscovery(listener) }
    }

    fun startHost(hostName: String) {
        stopRoom()
        localSenderName = hostName.trim().ifBlank { "مضيف سراج" }
        val roomCode = generateRoomCode()
        val ip = detectLocalIpv4()

        activeJob = scope.launch {
            try {
                val server = ServerSocket(SIRAJ_LAN_PORT)
                serverSocket = server
                _state.update {
                    it.copy(
                        mode = LanRoomMode.HOSTING,
                        hostIp = ip,
                        port = SIRAJ_LAN_PORT,
                        roomCode = roomCode,
                        guestCount = 0,
                        error = null,
                        messages = listOf(
                            LanChatMessage(
                                id = "sys-${System.currentTimeMillis()}",
                                sender = "النظام",
                                text = "تم فتح الغرفة المحلية ($ip:$SIRAJ_LAN_PORT) — الرمز: $roomCode",
                                timeLabel = nowTime(),
                                mine = false,
                                system = true,
                            ),
                        ),
                    )
                }
                registerNsdService(roomCode, localSenderName)

                while (isActive && !server.isClosed) {
                    val guest = server.accept()
                    launch { handleGuestConnection(guest, roomCode) }
                }
            } catch (e: Exception) {
                if (_state.value.mode == LanRoomMode.HOSTING) {
                    _state.update { it.copy(error = "تعذر تشغيل الخادم المحلي: ${e.message}") }
                }
            }
        }
    }

    private fun handleGuestConnection(socket: Socket, expectedCode: String) {
        var boundSender = ""
        var writerRef: Pair<String, BufferedWriter>? = null
        try {
            val reader = BufferedReader(InputStreamReader(socket.getInputStream(), Charsets.UTF_8))
            val writer = BufferedWriter(OutputStreamWriter(socket.getOutputStream(), Charsets.UTF_8))

            val firstLine = reader.readLine() ?: return
            // Milestone 8: Decrypt AEAD frame using roomCode (proves knowledge of roomCode cryptographically)
            val decodedFirst = runCatching {
                if (firstLine.startsWith(SirajLanAead.FRAME_PREFIX)) {
                    SirajLanAead.decryptFrame(expectedCode, firstLine)
                } else {
                    firstLine
                }
            }.getOrNull()
            val auth = decodedFirst?.let { runCatching { json.decodeFromString<LanPacket>(it) }.getOrNull() }
            if (auth == null || auth.type != "auth" || auth.code?.trim()?.uppercase(Locale.ROOT) != expectedCode) {
                writer.write(json.encodeToString(LanPacket(type = "error", text = "رمز الغرفة غير صحيح أو فشل التحقق التشفيري AEAD")) + "\n")
                writer.flush()
                socket.close()
                return
            }

            boundSender = auth.sender.trim().take(36).ifBlank { "ضيف" }
            writerRef = boundSender to writer
            guestWriters.add(writerRef)
            _state.update { it.copy(guestCount = guestWriters.size) }
            broadcastSystem("انضم $boundSender إلى الغرفة المشفّرة (AEAD)")

            // Flush store-and-forward messages queued before this guest connected
            val pending = storeForwardQueue.drainForRoom(expectedCode)
            for (queued in pending) {
                runCatching {
                    val frame = SirajLanAead.encryptFrame(expectedCode, queued.payloadJson)
                    writer.write(frame + "\n")
                    writer.flush()
                }
            }
            _state.update { it.copy(queuedPendingCount = storeForwardQueue.pendingCount(expectedCode)) }

            while (true) {
                val line = reader.readLine() ?: break
                if (line.length > 32_768) continue
                val plainJson = runCatching {
                    if (line.startsWith(SirajLanAead.FRAME_PREFIX)) {
                        SirajLanAead.decryptFrame(expectedCode, line)
                    } else line
                }.getOrNull() ?: continue
                val pkt = runCatching { json.decodeFromString<LanPacket>(plainJson) }.getOrNull() ?: continue
                if (pkt.type == "msg" && pkt.text.isNotBlank()) {
                    val verified = pkt.copy(
                        sender = boundSender,
                        text = pkt.text.trim().take(2000),
                        id = pkt.id.ifBlank { "lan-${System.currentTimeMillis()}" },
                    )
                    appendMessage(
                        LanChatMessage(
                            id = verified.id,
                            sender = verified.sender,
                            text = verified.text,
                            timeLabel = nowTime(),
                            mine = false,
                        ),
                    )
                    broadcastPacket(verified, exceptWriter = writer)
                }
            }
        } catch (_: Exception) {
            // Guest disconnected
        } finally {
            writerRef?.let { guestWriters.remove(it) }
            _state.update { it.copy(guestCount = guestWriters.size) }
            if (boundSender.isNotBlank() && _state.value.mode == LanRoomMode.HOSTING) {
                broadcastSystem("غادر $boundSender الغرفة")
            }
            runCatching { socket.close() }
        }
    }

    fun joinRoom(hostIp: String, roomCode: String, guestName: String, port: Int = SIRAJ_LAN_PORT) {
        stopRoom()
        localSenderName = guestName.trim().ifBlank { "ضيف سراج" }
        val cleanIp = hostIp.trim()
        val cleanCode = roomCode.trim().uppercase(Locale.ROOT)

        activeJob = scope.launch {
            try {
                val socket = Socket(cleanIp, port)
                clientSocket = socket
                val writer = BufferedWriter(OutputStreamWriter(socket.getOutputStream(), Charsets.UTF_8))
                val reader = BufferedReader(InputStreamReader(socket.getInputStream(), Charsets.UTF_8))
                clientWriter = writer

                val auth = LanPacket(type = "auth", code = cleanCode, sender = localSenderName)
                val encryptedAuth = SirajLanAead.encryptFrame(cleanCode, json.encodeToString(auth))
                writer.write(encryptedAuth + "\n")
                writer.flush()

                _state.update {
                    it.copy(
                        mode = LanRoomMode.JOINED,
                        hostIp = cleanIp,
                        port = port,
                        roomCode = cleanCode,
                        encryptedAead = true,
                        error = null,
                        messages = listOf(
                            LanChatMessage(
                                id = "sys-${System.currentTimeMillis()}",
                                sender = "النظام",
                                text = "متصل بالغرفة المحلية المشفّرة (AES-256-GCM AEAD) على $cleanIp",
                                timeLabel = nowTime(),
                                mine = false,
                                system = true,
                            ),
                        ),
                    )
                }

                while (isActive && !socket.isClosed) {
                    val line = reader.readLine() ?: break
                    val decodedJson = runCatching {
                        if (line.startsWith(SirajLanAead.FRAME_PREFIX)) {
                            SirajLanAead.decryptFrame(cleanCode, line)
                        } else line
                    }.getOrNull() ?: continue
                    val pkt = runCatching { json.decodeFromString<LanPacket>(decodedJson) }.getOrNull() ?: continue
                    when (pkt.type) {
                        "error" -> {
                            _state.update { it.copy(mode = LanRoomMode.IDLE, error = pkt.text) }
                            break
                        }
                        "system" -> appendMessage(
                            LanChatMessage(
                                id = pkt.id.ifBlank { "sys-${System.currentTimeMillis()}" },
                                sender = "النظام",
                                text = pkt.text,
                                timeLabel = nowTime(),
                                mine = false,
                                system = true,
                            ),
                        )
                        "msg" -> appendMessage(
                            LanChatMessage(
                                id = pkt.id.ifBlank { "lan-${System.currentTimeMillis()}" },
                                sender = pkt.sender,
                                text = pkt.text,
                                timeLabel = nowTime(),
                                mine = false,
                            ),
                        )
                    }
                }
            } catch (e: Exception) {
                _state.update {
                    it.copy(
                        mode = LanRoomMode.IDLE,
                        error = "تعذر الاتصال بالمضيف ($cleanIp): ${e.message ?: "تحقق من اتصال نفس شبكة Wi-Fi"}",
                    )
                }
            }
        }
    }

    fun sendMessage(rawText: String) {
        val clean = rawText.trim()
        if (clean.isEmpty() || _state.value.mode == LanRoomMode.IDLE) return
        val packet = LanPacket(
            type = "msg",
            sender = localSenderName,
            text = clean,
            id = "lan-${System.currentTimeMillis()}",
        )
        appendMessage(
            LanChatMessage(
                id = packet.id,
                sender = localSenderName,
                text = clean,
                timeLabel = nowTime(),
                mine = true,
            ),
        )
        scope.launch {
            val code = _state.value.roomCode
            if (_state.value.mode == LanRoomMode.HOSTING) {
                if (guestWriters.isEmpty() && code.isNotBlank()) {
                    storeForwardQueue.enqueue(QueuedOfflinePacket(packet.id, code, json.encodeToString(packet)))
                    _state.update { it.copy(queuedPendingCount = storeForwardQueue.pendingCount(code)) }
                } else {
                    broadcastPacket(packet)
                }
            } else {
                val frame = if (code.isNotBlank()) {
                    SirajLanAead.encryptFrame(code, json.encodeToString(packet))
                } else json.encodeToString(packet)
                runCatching {
                    clientWriter?.write(frame + "\n")
                    clientWriter?.flush()
                }
            }
        }
    }

    fun stopRoom() {
        unregisterNsdService()
        activeJob?.cancel()
        activeJob = null
        guestWriters.forEach { (_, w) -> runCatching { w.close() } }
        guestWriters.clear()
        runCatching { clientWriter?.close() }
        clientWriter = null
        runCatching { clientSocket?.close() }
        clientSocket = null
        runCatching { serverSocket?.close() }
        serverSocket = null
        storeForwardQueue.clear()
        _state.update {
            it.copy(
                mode = LanRoomMode.IDLE,
                guestCount = 0,
                roomCode = "",
                hostIp = "",
                queuedPendingCount = 0,
                messages = emptyList(),
                error = null,
            )
        }
    }

    private fun registerNsdService(roomCode: String, hostName: String) {
        val manager = nsdManager ?: return
        val safeName = hostName.replace("|", " ").take(18)
        val info = NsdServiceInfo().apply {
            serviceName = "Siraj|$roomCode|$safeName"
            serviceType = NSD_SERVICE_TYPE
            port = SIRAJ_LAN_PORT
        }
        val listener = object : NsdManager.RegistrationListener {
            override fun onServiceRegistered(serviceInfo: NsdServiceInfo) = Unit
            override fun onRegistrationFailed(serviceInfo: NsdServiceInfo, errorCode: Int) = Unit
            override fun onServiceUnregistered(serviceInfo: NsdServiceInfo) = Unit
            override fun onUnregistrationFailed(serviceInfo: NsdServiceInfo, errorCode: Int) = Unit
        }
        nsdRegistrationListener = listener
        runCatching { manager.registerService(info, NsdManager.PROTOCOL_DNS_SD, listener) }
    }

    private fun unregisterNsdService() {
        val listener = nsdRegistrationListener ?: return
        nsdRegistrationListener = null
        runCatching { nsdManager?.unregisterService(listener) }
    }

    private fun broadcastSystem(text: String) {
        val pkt = LanPacket(type = "system", sender = "النظام", text = text, id = "sys-${System.currentTimeMillis()}")
        appendMessage(
            LanChatMessage(
                id = pkt.id,
                sender = "النظام",
                text = text,
                timeLabel = nowTime(),
                mine = false,
                system = true,
            ),
        )
        broadcastPacket(pkt)
    }

    private fun broadcastPacket(packet: LanPacket, exceptWriter: BufferedWriter? = null) {
        val code = _state.value.roomCode
        val rawJson = json.encodeToString(packet)
        val wire = if (code.isNotBlank()) SirajLanAead.encryptFrame(code, rawJson) else rawJson
        val line = wire + "\n"
        for ((_, writer) in guestWriters) {
            if (writer === exceptWriter) continue
            runCatching {
                writer.write(line)
                writer.flush()
            }
        }
    }

    private fun appendMessage(msg: LanChatMessage) {
        _state.update { it.copy(messages = (it.messages + msg).takeLast(200)) }
    }

    companion object {
        private val rng = SecureRandom()
        private const val ALPHABET = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"

        fun generateRoomCode(): String {
            val suffix = (1..4).map { ALPHABET[rng.nextInt(ALPHABET.length)] }.joinToString("")
            return "SIRAJ-$suffix"
        }

        fun detectLocalIpv4(): String {
            return runCatching {
                val interfaces = NetworkInterface.getNetworkInterfaces()
                while (interfaces.hasMoreElements()) {
                    val iface = interfaces.nextElement()
                    if (!iface.isUp || iface.isLoopback) continue
                    val addrs = iface.inetAddresses
                    while (addrs.hasMoreElements()) {
                        val addr = addrs.nextElement()
                        if (addr is Inet4Address && !addr.isLoopbackAddress) {
                            return@runCatching addr.hostAddress ?: "127.0.0.1"
                        }
                    }
                }
                "127.0.0.1"
            }.getOrDefault("127.0.0.1")
        }

        private fun nowTime(): String = SimpleDateFormat("HH:mm", Locale.US).format(Date())
    }
}
