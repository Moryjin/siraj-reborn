package com.app.sirajmessenger.data.offline

import android.Manifest
import android.annotation.SuppressLint
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothManager
import android.bluetooth.BluetoothServerSocket
import android.bluetooth.BluetoothSocket
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.content.ContextCompat
import com.app.sirajmessenger.core.security.SirajLanAead
import com.app.sirajmessenger.data.lan.LanChatMessage
import com.app.sirajmessenger.data.lan.LanPacket
import com.app.sirajmessenger.data.lan.LanRoomEngine
import com.app.sirajmessenger.data.lan.LanRoomMode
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
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.BufferedReader
import java.io.BufferedWriter
import java.io.InputStreamReader
import java.io.OutputStreamWriter
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID

enum class OfflineTransportKind {
    WIFI_LAN_AEAD,
    BLUETOOTH_RFCOMM,
}

data class QueuedOfflinePacket(
    val id: String,
    val roomCode: String,
    val payloadJson: String,
    val queuedAtMs: Long = System.currentTimeMillis(),
)

/**
 * Milestone 8: In-memory bounded Store-and-Forward queue for offline rooms.
 * Buffers messages sent while a peer/guest is momentarily disconnected and flushes
 * them automatically upon reconnect (every frame remains AEAD-encrypted on the wire).
 */
class OfflineStoreForwardQueue(private val maxCapacity: Int = 100) {
    private val queue = ArrayDeque<QueuedOfflinePacket>()

    @Synchronized
    fun enqueue(packet: QueuedOfflinePacket) {
        if (queue.any { it.id == packet.id }) return
        if (queue.size >= maxCapacity) {
            queue.removeFirst()
        }
        queue.addLast(packet)
    }

    @Synchronized
    fun drainForRoom(roomCode: String): List<QueuedOfflinePacket> {
        val norm = roomCode.trim().uppercase(Locale.ROOT)
        val matched = queue.filter { it.roomCode.equals(norm, ignoreCase = true) }
        queue.removeAll { it.roomCode.equals(norm, ignoreCase = true) }
        return matched
    }

    @Synchronized
    fun pendingCount(roomCode: String? = null): Int =
        if (roomCode == null) queue.size else queue.count { it.roomCode.equals(roomCode, ignoreCase = true) }

    @Synchronized
    fun clear() = queue.clear()
}

data class BondedBluetoothPeer(
    val name: String,
    val address: String,
)

data class BluetoothRoomUiState(
    val supported: Boolean = false,
    val enabled: Boolean = false,
    val hasPermission: Boolean = false,
    val mode: LanRoomMode = LanRoomMode.IDLE,
    val roomCode: String = "",
    val connectedPeerName: String = "",
    val bondedPeers: List<BondedBluetoothPeer> = emptyList(),
    val messages: List<LanChatMessage> = emptyList(),
    val queuedPendingCount: Int = 0,
    val error: String? = null,
)

/**
 * Milestone 8: Real Android Bluetooth Classic RFCOMM Transport with AES-256-GCM AEAD framing.
 * Operates over standard SPP/RFCOMM sockets between paired Android devices with zero internet.
 * Honesty note: Requires two physical Android devices paired over Bluetooth for live end-to-end validation.
 */
class BluetoothRoomEngine(context: Context) {
    private val appContext = context.applicationContext
    private val btManager = appContext.getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager
    private val adapter: BluetoothAdapter? = btManager?.adapter
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val json = Json { ignoreUnknownKeys = true }
    private val storeForwardQueue = OfflineStoreForwardQueue()

    private val _state = MutableStateFlow(
        BluetoothRoomUiState(
            supported = adapter != null,
            enabled = adapter?.isEnabled == true,
            hasPermission = hasBluetoothPermission(),
        ),
    )
    val state: StateFlow<BluetoothRoomUiState> = _state.asStateFlow()

    private var serverSocket: BluetoothServerSocket? = null
    private var activeSocket: BluetoothSocket? = null
    private var activeWriter: BufferedWriter? = null
    private var activeJob: Job? = null
    private var localSenderName: String = "مستخدم سراج"

    fun hasBluetoothPermission(): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            ContextCompat.checkSelfPermission(appContext, Manifest.permission.BLUETOOTH_CONNECT) ==
                PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
    }

    @SuppressLint("MissingPermission")
    fun refreshBondedPeers() {
        val perm = hasBluetoothPermission()
        val bt = adapter
        val enabled = bt?.isEnabled == true
        if (!perm || bt == null || !enabled) {
            _state.update {
                it.copy(
                    supported = bt != null,
                    enabled = enabled,
                    hasPermission = perm,
                    bondedPeers = emptyList(),
                )
            }
            return
        }
        val peers = runCatching {
            bt.bondedDevices.orEmpty().map { dev ->
                BondedBluetoothPeer(
                    name = dev.name?.takeIf { it.isNotBlank() } ?: "جهاز بلوتوث",
                    address = dev.address,
                )
            }.sortedBy { it.name.lowercase(Locale.ROOT) }
        }.getOrDefault(emptyList())

        _state.update {
            it.copy(
                supported = true,
                enabled = true,
                hasPermission = true,
                bondedPeers = peers,
                error = null,
            )
        }
    }

    @SuppressLint("MissingPermission")
    fun startHost(hostName: String) {
        stop()
        if (!hasBluetoothPermission()) {
            _state.update { it.copy(error = "يلزم منح إذن البلوتوث (BLUETOOTH_CONNECT) أولاً.") }
            return
        }
        val bt = adapter ?: run {
            _state.update { it.copy(error = "البلوتوث غير مدعوم على هذا الجهاز.") }
            return
        }
        if (!bt.isEnabled) {
            _state.update { it.copy(error = "يرجى تفعيل البلوتوث من إعدادات الهاتف أولاً.") }
            return
        }

        localSenderName = hostName.trim().ifBlank { "مضيف سراج" }
        val roomCode = LanRoomEngine.generateRoomCode()

        activeJob = scope.launch {
            try {
                val server = bt.listenUsingRfcommWithServiceRecord("SirajOfflineAEAD", SIRAJ_BT_UUID)
                serverSocket = server
                _state.update {
                    it.copy(
                        mode = LanRoomMode.HOSTING,
                        roomCode = roomCode,
                        connectedPeerName = "",
                        error = null,
                        messages = listOf(
                            systemMsg("غرفة بلوتوث RFCOMM مشفّرة (AEAD) جاهزة — الرمز: $roomCode"),
                        ),
                    )
                }
                val peerSocket = server.accept()
                runCatching { server.close() }
                serverSocket = null
                handleConnectedSocket(peerSocket, roomCode, isHost = true)
            } catch (e: Exception) {
                if (_state.value.mode != LanRoomMode.IDLE) {
                    _state.update { it.copy(mode = LanRoomMode.IDLE, error = "توقفت جلسة البلوتوث: ${e.message}") }
                }
            }
        }
    }

    @SuppressLint("MissingPermission")
    fun connectToPeer(deviceAddress: String, roomCode: String, guestName: String) {
        stop()
        if (!hasBluetoothPermission()) {
            _state.update { it.copy(error = "يلزم منح إذن البلوتوث أولاً.") }
            return
        }
        val bt = adapter ?: return
        val cleanCode = roomCode.trim().uppercase(Locale.ROOT)
        if (cleanCode.length < 4) {
            _state.update { it.copy(error = "أدخل رمز الغرفة (مثل SIRAJ-AB12).") }
            return
        }
        localSenderName = guestName.trim().ifBlank { "ضيف سراج" }

        activeJob = scope.launch {
            try {
                val device: BluetoothDevice = bt.getRemoteDevice(deviceAddress)
                val socket = device.createRfcommSocketToServiceRecord(SIRAJ_BT_UUID)
                runCatching { bt.cancelDiscovery() }
                socket.connect()
                handleConnectedSocket(socket, cleanCode, isHost = false)
            } catch (e: Exception) {
                _state.update {
                    it.copy(
                        mode = LanRoomMode.IDLE,
                        error = "تعذر الاتصال عبر بلوتوث: ${e.message ?: "تأكد أن الطرف الآخر فتح الغرفة"}",
                    )
                }
            }
        }
    }

    @SuppressLint("MissingPermission")
    private fun handleConnectedSocket(socket: BluetoothSocket, roomCode: String, isHost: Boolean) {
        activeSocket = socket
        val reader = BufferedReader(InputStreamReader(socket.inputStream, Charsets.UTF_8))
        val writer = BufferedWriter(OutputStreamWriter(socket.outputStream, Charsets.UTF_8))
        activeWriter = writer

        val peerName = runCatching { socket.remoteDevice?.name }.getOrNull().orEmpty().ifBlank { "جهاز مجاور" }
        _state.update {
            it.copy(
                mode = if (isHost) LanRoomMode.HOSTING else LanRoomMode.JOINED,
                roomCode = roomCode,
                connectedPeerName = peerName,
                error = null,
            )
        }
        appendMessage(systemMsg("تم الاتصال المشفّر (AEAD) مع $peerName عبر بلوتوث."))

        // Flush any store-and-forward queued messages for this room
        val queued = storeForwardQueue.drainForRoom(roomCode)
        for (item in queued) {
            runCatching {
                val frame = SirajLanAead.encryptFrame(roomCode, item.payloadJson)
                writer.write(frame + "\n")
                writer.flush()
            }
        }
        _state.update { it.copy(queuedPendingCount = storeForwardQueue.pendingCount(roomCode)) }

        try {
            while (socket.isConnected) {
                val line = reader.readLine() ?: break
                val decodedJson = runCatching { SirajLanAead.decryptFrame(roomCode, line) }.getOrNull() ?: continue
                val pkt = runCatching { json.decodeFromString<LanPacket>(decodedJson) }.getOrNull() ?: continue
                if (pkt.type == "msg" && pkt.text.isNotBlank()) {
                    appendMessage(
                        LanChatMessage(
                            id = pkt.id.ifBlank { "bt-${System.currentTimeMillis()}" },
                            sender = pkt.sender.ifBlank { peerName },
                            text = pkt.text,
                            timeLabel = nowTime(),
                            mine = false,
                        ),
                    )
                }
            }
        } catch (_: Exception) {
            // Peer disconnected
        } finally {
            activeWriter = null
            runCatching { socket.close() }
            activeSocket = null
            appendMessage(systemMsg("انقطع اتصال البلوتوث مع $peerName."))
        }
    }

    fun sendMessage(rawText: String) {
        val clean = rawText.trim()
        val roomCode = _state.value.roomCode
        if (clean.isEmpty() || roomCode.isBlank()) return

        val packet = LanPacket(
            type = "msg",
            sender = localSenderName,
            text = clean,
            id = "bt-${System.currentTimeMillis()}",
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
        val payloadJson = json.encodeToString(packet)
        scope.launch {
            val writer = activeWriter
            if (writer == null) {
                storeForwardQueue.enqueue(QueuedOfflinePacket(packet.id, roomCode, payloadJson))
                _state.update { it.copy(queuedPendingCount = storeForwardQueue.pendingCount(roomCode)) }
                return@launch
            }
            val ok = runCatching {
                val encrypted = SirajLanAead.encryptFrame(roomCode, payloadJson)
                writer.write(encrypted + "\n")
                writer.flush()
                true
            }.getOrDefault(false)
            if (!ok) {
                storeForwardQueue.enqueue(QueuedOfflinePacket(packet.id, roomCode, payloadJson))
                _state.update { it.copy(queuedPendingCount = storeForwardQueue.pendingCount(roomCode)) }
            }
        }
    }

    fun stop() {
        activeJob?.cancel()
        activeJob = null
        runCatching { activeWriter?.close() }
        activeWriter = null
        runCatching { activeSocket?.close() }
        activeSocket = null
        runCatching { serverSocket?.close() }
        serverSocket = null
        storeForwardQueue.clear()
        _state.update {
            it.copy(
                mode = LanRoomMode.IDLE,
                roomCode = "",
                connectedPeerName = "",
                messages = emptyList(),
                queuedPendingCount = 0,
                error = null,
            )
        }
    }

    private fun appendMessage(msg: LanChatMessage) {
        _state.update { it.copy(messages = (it.messages + msg).takeLast(200)) }
    }

    private fun systemMsg(text: String) = LanChatMessage(
        id = "bt-sys-${System.currentTimeMillis()}-${(100..999).random()}",
        sender = "النظام",
        text = text,
        timeLabel = nowTime(),
        mine = false,
        system = true,
    )

    companion object {
        val SIRAJ_BT_UUID: UUID = UUID.fromString("9f2a4b6c-71a4-4e52-9d8a-51c202651a01")
        private fun nowTime(): String = SimpleDateFormat("HH:mm", Locale.US).format(Date())
    }
}
