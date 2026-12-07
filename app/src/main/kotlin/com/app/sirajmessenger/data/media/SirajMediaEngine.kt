package com.app.sirajmessenger.data.media

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.media.MediaPlayer
import android.media.MediaRecorder
import android.net.Uri
import android.os.Build
import android.provider.OpenableColumns
import com.app.sirajmessenger.data.model.MediaAttachment
import com.app.sirajmessenger.data.model.MediaAttachmentType
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import kotlin.math.max
import kotlin.math.min

data class VoiceRecordingState(
    val isRecording: Boolean = false,
    val elapsedSeconds: Int = 0,
    val liveWaveform: List<Int> = emptyList(),
    val error: String? = null,
)

data class VoicePlaybackState(
    val activeMessageId: String? = null,
    val isPlaying: Boolean = false,
    val progress: Float = 0f,
    val playbackSpeed: Float = 1.0f,
)

/**
 * Milestone 7: Real Android Media Processing, LRU Disk Cache, Voice Recorder & Voice Player.
 * Zero mock data: uses real BitmapFactory downsampling, MediaRecorder (M4A/AAC), and MediaPlayer.
 */
class SirajMediaEngine(context: Context) {
    private val appContext = context.applicationContext
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private val mediaRoot = File(appContext.filesDir, "siraj_media").apply { mkdirs() }
    private val imagesDir = File(mediaRoot, "images").apply { mkdirs() }
    private val voiceDir = File(mediaRoot, "voice").apply { mkdirs() }
    private val filesDir = File(mediaRoot, "files").apply { mkdirs() }

    private var recorder: MediaRecorder? = null
    private var activeVoiceFile: File? = null
    private var recordingStartMs: Long = 0L
    private var recordingTicker: Job? = null
    private val recordedBars = mutableListOf<Int>()

    private val _recordingState = MutableStateFlow(VoiceRecordingState())
    val recordingState: StateFlow<VoiceRecordingState> = _recordingState.asStateFlow()

    private var player: MediaPlayer? = null
    private var playbackTicker: Job? = null
    private val _playbackState = MutableStateFlow(VoicePlaybackState())
    val playbackState: StateFlow<VoicePlaybackState> = _playbackState.asStateFlow()

    suspend fun importUriAttachment(uri: Uri, forcedType: MediaAttachmentType? = null): Result<MediaAttachment> =
        withContext(Dispatchers.IO) {
            runCatching {
                val cr = appContext.contentResolver
                val mime = cr.getType(uri) ?: "application/octet-stream"
                val originalName = queryDisplayName(uri) ?: "siraj_${System.currentTimeMillis()}"
                val type = forcedType ?: when {
                    mime.startsWith("image/") -> MediaAttachmentType.IMAGE
                    mime.startsWith("audio/") -> MediaAttachmentType.AUDIO
                    mime.startsWith("video/") -> MediaAttachmentType.VIDEO
                    else -> MediaAttachmentType.FILE
                }

                val outFile = if (type == MediaAttachmentType.IMAGE) {
                    compressImageToCache(uri, originalName)
                } else {
                    copyRawFileToCache(uri, originalName, maxBytes = MAX_ATTACHMENT_BYTES)
                }

                enforceLruCacheLimit(mediaRoot, MAX_LOCAL_CACHE_BYTES)

                MediaAttachment(
                    type = type,
                    fileName = outFile.name,
                    mimeType = if (type == MediaAttachmentType.IMAGE) "image/jpeg" else mime,
                    sizeBytes = outFile.length(),
                    localPath = outFile.absolutePath,
                )
            }
        }

    private fun compressImageToCache(uri: Uri, originalName: String): File {
        val cr = appContext.contentResolver
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        cr.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }

        val maxDim = max(bounds.outWidth, bounds.outHeight).coerceAtLeast(1)
        var sample = 1
        while (maxDim / sample > 1280) {
            sample *= 2
        }
        val decodeOpts = BitmapFactory.Options().apply { inSampleSize = sample }
        val decoded = cr.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, decodeOpts) }
            ?: error("تعذر قراءة الصورة المختارة.")

        val scaled = scaleDownIfNeeded(decoded, maxDimension = 1280)
        val safeBase = originalName.substringBeforeLast('.').replace(Regex("[^a-zA-Z0-9._-]"), "_").take(32)
        val outFile = File(imagesDir, "${safeBase}_${System.currentTimeMillis()}.jpg")
        FileOutputStream(outFile).use { fos ->
            scaled.compress(Bitmap.CompressFormat.JPEG, 82, fos)
        }
        if (scaled !== decoded) decoded.recycle()
        scaled.recycle()
        return outFile
    }

    private fun scaleDownIfNeeded(bitmap: Bitmap, maxDimension: Int): Bitmap {
        val w = bitmap.width
        val h = bitmap.height
        val largest = max(w, h)
        if (largest <= maxDimension) return bitmap
        val ratio = maxDimension.toFloat() / largest.toFloat()
        val newW = (w * ratio).toInt().coerceAtLeast(1)
        val newH = (h * ratio).toInt().coerceAtLeast(1)
        return Bitmap.createScaledBitmap(bitmap, newW, newH, true)
    }

    private fun copyRawFileToCache(uri: Uri, originalName: String, maxBytes: Long): File {
        val safeName = originalName.replace(Regex("[^a-zA-Z0-9._-]"), "_").take(48)
        val outFile = File(filesDir, "${System.currentTimeMillis()}_$safeName")
        val cr = appContext.contentResolver
        cr.openInputStream(uri)?.use { input ->
            FileOutputStream(outFile).use { output ->
                val buf = ByteArray(16 * 1024)
                var total = 0L
                while (true) {
                    val read = input.read(buf)
                    if (read <= 0) break
                    total += read
                    if (total > maxBytes) {
                        outFile.delete()
                        error("يتجاوز الملف الحد الأقصى المسموح به (15 MB).")
                    }
                    output.write(buf, 0, read)
                }
            }
        } ?: error("تعذر فتح الملف المختار.")
        return outFile
    }

    private fun queryDisplayName(uri: Uri): String? = runCatching {
        appContext.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
            if (c.moveToFirst()) c.getString(0) else null
        }
    }.getOrNull()

    // ---- Real Voice Note Recording (M4A / AAC) ----

    fun startVoiceRecording(): Boolean {
        stopVoicePlayback()
        cancelVoiceRecording()
        return runCatching {
            val outFile = File(voiceDir, "voice_${System.currentTimeMillis()}.m4a")
            val mr = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                MediaRecorder(appContext)
            } else {
                @Suppress("DEPRECATION")
                MediaRecorder()
            }
            mr.setAudioSource(MediaRecorder.AudioSource.MIC)
            mr.setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
            mr.setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
            mr.setAudioEncodingBitRate(64_000)
            mr.setAudioSamplingRate(22_050)
            mr.setOutputFile(outFile.absolutePath)
            mr.prepare()
            mr.start()

            recorder = mr
            activeVoiceFile = outFile
            recordingStartMs = System.currentTimeMillis()
            recordedBars.clear()
            _recordingState.value = VoiceRecordingState(isRecording = true, elapsedSeconds = 0)

            recordingTicker = scope.launch {
                while (isActive) {
                    delay(200L)
                    val amp = runCatching { recorder?.maxAmplitude ?: 0 }.getOrDefault(0)
                    val norm = ((amp / 32767f) * 100f).toInt().coerceIn(8, 100)
                    recordedBars.add(norm)
                    val elapsed = ((System.currentTimeMillis() - recordingStartMs) / 1000L).toInt()
                    _recordingState.value = VoiceRecordingState(
                        isRecording = true,
                        elapsedSeconds = elapsed,
                        liveWaveform = recordedBars.takeLast(24),
                    )
                }
            }
            true
        }.getOrElse { err ->
            _recordingState.value = VoiceRecordingState(error = "تعذر بدء التسجيل: ${err.message}")
            false
        }
    }

    fun stopAndFinishVoiceRecording(): MediaAttachment? {
        recordingTicker?.cancel()
        recordingTicker = null
        val mr = recorder
        val file = activeVoiceFile
        recorder = null
        activeVoiceFile = null
        val durationSec = max(1, ((System.currentTimeMillis() - recordingStartMs) / 1000L).toInt())
        val bars = downsampleWaveform(recordedBars, targetBars = 20)
        recordedBars.clear()
        _recordingState.value = VoiceRecordingState()

        if (mr == null || file == null) return null
        val ok = runCatching {
            mr.stop()
            mr.release()
            file.exists() && file.length() > 512L
        }.getOrDefault(false)
        if (!ok) {
            runCatching { mr.release() }
            file.delete()
            return null
        }
        enforceLruCacheLimit(mediaRoot, MAX_LOCAL_CACHE_BYTES)
        return MediaAttachment(
            type = MediaAttachmentType.AUDIO,
            fileName = file.name,
            mimeType = "audio/mp4",
            sizeBytes = file.length(),
            localPath = file.absolutePath,
            durationSec = durationSec,
            waveform = bars,
        )
    }

    fun cancelVoiceRecording() {
        recordingTicker?.cancel()
        recordingTicker = null
        runCatching { recorder?.stop() }
        runCatching { recorder?.release() }
        recorder = null
        activeVoiceFile?.delete()
        activeVoiceFile = null
        recordedBars.clear()
        _recordingState.value = VoiceRecordingState()
    }

    // ---- Real Voice Note Playback (MediaPlayer) ----

    fun toggleVoicePlayback(messageId: String, localPathOrUrl: String) {
        val current = _playbackState.value
        if (current.activeMessageId == messageId && current.isPlaying) {
            stopVoicePlayback()
            return
        }
        stopVoicePlayback()
        runCatching {
            val currentSpeed = _playbackState.value.playbackSpeed
            val mp = MediaPlayer().apply {
                setDataSource(localPathOrUrl)
                prepare()
                runCatching { playbackParams = playbackParams.setSpeed(currentSpeed) }
                start()
                setOnCompletionListener { stopVoicePlayback() }
            }
            player = mp
            _playbackState.value = VoicePlaybackState(
                activeMessageId = messageId,
                isPlaying = true,
                progress = 0f,
                playbackSpeed = currentSpeed,
            )
            playbackTicker = scope.launch {
                while (isActive) {
                    delay(120L)
                    val activePlayer = player ?: break
                    val dur = activePlayer.duration.coerceAtLeast(1)
                    val pos = activePlayer.currentPosition.coerceIn(0, dur)
                    _playbackState.value = VoicePlaybackState(
                        activeMessageId = messageId,
                        isPlaying = activePlayer.isPlaying,
                        progress = pos.toFloat() / dur.toFloat(),
                        playbackSpeed = _playbackState.value.playbackSpeed,
                    )
                    if (!activePlayer.isPlaying) break
                }
            }
        }.onFailure {
            stopVoicePlayback()
        }
    }

    fun cyclePlaybackSpeed(): Float {
        val next = when (_playbackState.value.playbackSpeed) {
            1.0f -> 1.5f
            1.5f -> 2.0f
            else -> 1.0f
        }
        runCatching {
            player?.let { mp ->
                mp.playbackParams = mp.playbackParams.setSpeed(next)
            }
        }
        _playbackState.value = _playbackState.value.copy(playbackSpeed = next)
        return next
    }

    fun stopVoicePlayback() {
        val savedSpeed = _playbackState.value.playbackSpeed
        playbackTicker?.cancel()
        playbackTicker = null
        runCatching { player?.stop() }
        runCatching { player?.release() }
        player = null
        _playbackState.value = VoicePlaybackState(playbackSpeed = savedSpeed)
    }

    fun release() {
        cancelVoiceRecording()
        stopVoicePlayback()
    }

    companion object {
        const val MAX_ATTACHMENT_BYTES = 15L * 1024L * 1024L
        const val MAX_LOCAL_CACHE_BYTES = 60L * 1024L * 1024L

        fun downsampleWaveform(samples: List<Int>, targetBars: Int = 20): List<Int> {
            if (samples.isEmpty()) return List(targetBars) { 25 }
            if (samples.size <= targetBars) return samples.map { it.coerceIn(8, 100) }
            val step = samples.size.toFloat() / targetBars.toFloat()
            return List(targetBars) { i ->
                val start = (i * step).toInt()
                val end = min(samples.size, ((i + 1) * step).toInt().coerceAtLeast(start + 1))
                val avg = samples.subList(start, end).average().toInt()
                avg.coerceIn(8, 100)
            }
        }

        fun enforceLruCacheLimit(rootDir: File, maxBytes: Long): Long {
            val allFiles = rootDir.walkTopDown().filter { it.isFile }.sortedBy { it.lastModified() }.toList()
            var total = allFiles.sumOf { it.length() }
            for (file in allFiles) {
                if (total <= maxBytes) break
                val size = file.length()
                if (file.delete()) {
                    total -= size
                }
            }
            return total
        }
    }
}
