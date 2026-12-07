package com.app.sirajmessenger.ui.screens

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.InsertDriveFile
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.content.FileProvider
import com.app.sirajmessenger.data.media.VoicePlaybackState
import com.app.sirajmessenger.data.media.VoiceRecordingState
import com.app.sirajmessenger.data.model.MediaAttachment
import com.app.sirajmessenger.data.model.MediaAttachmentType
import com.app.sirajmessenger.data.model.SirajMediaWireCodec
import com.app.sirajmessenger.ui.theme.LocalSirajPalette
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.net.URL

/**
 * Milestone 7: Inline Media / Voice Note / File attachment card rendered alongside message bubbles.
 */
@Composable
fun MessageAttachmentCard(
    messageId: String,
    attachment: MediaAttachment,
    fromMe: Boolean,
    playbackState: VoicePlaybackState,
    onToggleVoice: (String, String) -> Unit,
    onOpenImage: (MediaAttachment) -> Unit,
    onCycleVoiceSpeed: () -> Unit = {},
) {
    val palette = LocalSirajPalette.current
    val context = LocalContext.current
    val isThisPlaying = playbackState.activeMessageId == messageId && playbackState.isPlaying

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 2.dp),
        horizontalArrangement = if (fromMe) Arrangement.End else Arrangement.Start,
    ) {
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = if (fromMe) palette.myBubble.copy(alpha = 0.92f) else palette.elevated,
            border = BorderStroke(1.dp, palette.border),
            modifier = Modifier.fillMaxWidth(0.76f),
        ) {
            when (attachment.type) {
                MediaAttachmentType.IMAGE -> {
                    var bmp by remember(attachment.localPath, attachment.remoteUrl) { mutableStateOf<Bitmap?>(null) }
                    LaunchedEffect(attachment.localPath, attachment.remoteUrl) {
                        bmp = loadAttachmentBitmap(attachment, maxDim = 640)
                    }
                    Column(
                        modifier = Modifier
                            .clickable { onOpenImage(attachment) }
                            .padding(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        val imageBitmap = bmp
                        if (imageBitmap != null) {
                            Image(
                                bitmap = imageBitmap.asImageBitmap(),
                                contentDescription = attachment.fileName,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(170.dp)
                                    .clip(RoundedCornerShape(12.dp)),
                            )
                        } else {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(110.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(palette.surface),
                                contentAlignment = Alignment.Center,
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    Icon(Icons.Rounded.Image, contentDescription = null, tint = palette.primary)
                                    Text(
                                        attachment.fileName,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = palette.text,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                            }
                        }
                        Text(
                            "${attachment.fileName} · ${SirajMediaWireCodec.formatBytes(attachment.sizeBytes)}",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (fromMe) palette.myBubbleText.copy(alpha = 0.8f) else palette.muted,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }

                MediaAttachmentType.AUDIO -> {
                    val playableSource = attachment.localPath ?: attachment.remoteUrl
                    val bars = attachment.waveform.ifEmpty { listOf(22, 45, 70, 38, 82, 55, 40, 66, 30, 52, 74, 36) }
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Surface(
                            onClick = {
                                if (!playableSource.isNullOrBlank()) {
                                    onToggleVoice(messageId, playableSource)
                                }
                            },
                            shape = CircleShape,
                            color = if (fromMe) palette.primaryInk.copy(alpha = 0.2f) else palette.primary,
                            modifier = Modifier.size(40.dp),
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = if (isThisPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                    contentDescription = if (isThisPlaying) "إيقاف" else "تشغيل",
                                    tint = if (fromMe) palette.myBubbleText else palette.primaryInk,
                                )
                            }
                        }
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(24.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(2.dp),
                            ) {
                                bars.forEachIndexed { idx, amp ->
                                    val barFraction = (idx + 1).toFloat() / bars.size.toFloat()
                                    val filled = isThisPlaying && barFraction <= playbackState.progress
                                    Box(
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(((amp.coerceIn(15, 100) / 100f) * 22f).dp)
                                            .clip(RoundedCornerShape(3.dp))
                                            .background(
                                                when {
                                                    filled -> palette.mint
                                                    fromMe -> palette.myBubbleText.copy(alpha = 0.72f)
                                                    else -> palette.primary.copy(alpha = 0.55f)
                                                },
                                            ),
                                    )
                                }
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Text(
                                    text = "رسالة صوتية · ${attachment.durationSec} ثانية",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (fromMe) palette.myBubbleText.copy(alpha = 0.8f) else palette.muted,
                                )
                                Surface(
                                    onClick = onCycleVoiceSpeed,
                                    shape = RoundedCornerShape(999.dp),
                                    color = if (fromMe) Color.White.copy(alpha = 0.22f) else palette.primarySoft,
                                ) {
                                    val speedLabel = when (playbackState.playbackSpeed) {
                                        1.5f -> "1.5x"
                                        2.0f -> "2x"
                                        else -> "1x"
                                    }
                                    Text(
                                        text = speedLabel,
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = if (fromMe) Color.White else palette.primary,
                                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
                                    )
                                }
                            }
                        }
                    }
                }

                MediaAttachmentType.FILE, MediaAttachmentType.VIDEO -> {
                    Row(
                        modifier = Modifier
                            .clickable { openLocalAttachmentExternally(context, attachment) }
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Icon(
                            Icons.AutoMirrored.Rounded.InsertDriveFile,
                            contentDescription = null,
                            tint = if (fromMe) palette.myBubbleText else palette.primary,
                            modifier = Modifier.size(28.dp),
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                attachment.fileName,
                                style = MaterialTheme.typography.labelLarge,
                                color = if (fromMe) palette.myBubbleText else palette.text,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                "${attachment.mimeType} · ${SirajMediaWireCodec.formatBytes(attachment.sizeBytes)}",
                                style = MaterialTheme.typography.labelSmall,
                                color = if (fromMe) palette.myBubbleText.copy(alpha = 0.75f) else palette.muted,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        Icon(
                            Icons.Rounded.OpenInNew,
                            contentDescription = "فتح الملف",
                            tint = if (fromMe) palette.myBubbleText else palette.primary,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }
            }
        }
    }
}

/**
 * Live Voice Recording Bar displayed above the composer while capturing M4A audio.
 */
@Composable
fun VoiceRecordingLiveBar(
    recording: VoiceRecordingState,
    onCancel: () -> Unit,
    onSendVoice: () -> Unit,
) {
    val palette = LocalSirajPalette.current
    Surface(
        color = palette.dangerSoft,
        border = BorderStroke(1.dp, palette.danger.copy(alpha = 0.45f)),
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 4.dp),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Icon(Icons.Rounded.GraphicEq, contentDescription = null, tint = palette.danger)
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    "جارٍ التسجيل الصوتي… ${recording.elapsedSeconds}ث",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = palette.danger,
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    recording.liveWaveform.takeLast(18).forEach { amp ->
                        Box(
                            modifier = Modifier
                                .width(4.dp)
                                .height(((amp.coerceIn(15, 100) / 100f) * 14f).dp)
                                .clip(RoundedCornerShape(2.dp))
                                .background(palette.danger),
                        )
                    }
                }
            }
            IconButton(onClick = onCancel) {
                Icon(Icons.Rounded.Delete, contentDescription = "إلغاء التسجيل", tint = palette.muted)
            }
            Surface(
                onClick = onSendVoice,
                shape = CircleShape,
                color = palette.primary,
                modifier = Modifier.size(40.dp),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(Icons.AutoMirrored.Rounded.Send, contentDescription = "إرسال الصوت", tint = palette.primaryInk, modifier = Modifier.size(18.dp))
                }
            }
        }
    }
}

/**
 * Full-Screen Image Viewer Dialog (Milestone 7).
 */
@Composable
fun FullScreenImageViewerDialog(
    attachment: MediaAttachment,
    onDismiss: () -> Unit,
) {
    var bmp by remember(attachment) { mutableStateOf<Bitmap?>(null) }
    LaunchedEffect(attachment) {
        bmp = loadAttachmentBitmap(attachment, maxDim = 1600)
    }
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 0.94f)),
        ) {
            val loaded = bmp
            if (loaded != null) {
                Image(
                    bitmap = loaded.asImageBitmap(),
                    contentDescription = attachment.fileName,
                    contentScale = ContentScale.Fit,
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(16.dp),
                )
            } else {
                Text(
                    attachment.fileName,
                    color = Color.White,
                    modifier = Modifier.align(Alignment.Center),
                )
            }
            Surface(
                onClick = onDismiss,
                shape = CircleShape,
                color = Color.White.copy(alpha = 0.16f),
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(20.dp)
                    .size(44.dp),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(Icons.Rounded.Close, contentDescription = "إغلاق", tint = Color.White)
                }
            }
            Text(
                "${attachment.fileName} · ${SirajMediaWireCodec.formatBytes(attachment.sizeBytes)}",
                color = Color.White.copy(alpha = 0.85f),
                style = MaterialTheme.typography.bodySmall,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(20.dp),
            )
        }
    }
}

private suspend fun loadAttachmentBitmap(attachment: MediaAttachment, maxDim: Int): Bitmap? =
    withContext(Dispatchers.IO) {
        runCatching {
            val local = attachment.localPath?.let { File(it) }
            if (local != null && local.exists()) {
                val opts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                BitmapFactory.decodeFile(local.absolutePath, opts)
                var sample = 1
                val largest = maxOf(opts.outWidth, opts.outHeight).coerceAtLeast(1)
                while (largest / sample > maxDim) sample *= 2
                BitmapFactory.decodeFile(local.absolutePath, BitmapFactory.Options().apply { inSampleSize = sample })
            } else if (!attachment.remoteUrl.isNullOrBlank()) {
                URL(attachment.remoteUrl).openStream().use { BitmapFactory.decodeStream(it) }
            } else null
        }.getOrNull()
    }

private fun openLocalAttachmentExternally(context: Context, attachment: MediaAttachment) {
    val file = attachment.localPath?.let { File(it) } ?: return
    if (!file.exists()) return
    runCatching {
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        val intent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, attachment.mimeType)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(intent, attachment.fileName))
    }
}
