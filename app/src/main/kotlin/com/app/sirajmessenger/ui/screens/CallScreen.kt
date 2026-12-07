package com.app.sirajmessenger.ui.screens

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateIntOffsetAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.CallEnd
import androidx.compose.material.icons.rounded.Cameraswitch
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.MicOff
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material.icons.rounded.VideocamOff
import androidx.compose.material.icons.rounded.VolumeOff
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import org.webrtc.RendererCommon
import org.webrtc.SurfaceViewRenderer
import com.app.sirajmessenger.SirajViewModel
import com.app.sirajmessenger.data.calls.CallPhase
import com.app.sirajmessenger.data.calls.IncomingCallOffer
import com.app.sirajmessenger.data.calls.SirajCallEngine
import com.app.sirajmessenger.data.model.CallType
import com.app.sirajmessenger.data.model.SirajPipSnapMath
import com.app.sirajmessenger.data.security.ScreenshotRoastEvent
import com.app.sirajmessenger.ui.components.AvatarBadge
import com.app.sirajmessenger.ui.components.CallVoiceHaloCanvas
import com.app.sirajmessenger.ui.components.StatusChip
import kotlin.math.roundToInt
import com.app.sirajmessenger.ui.theme.LocalSirajPalette
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.TextButton
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties

/**
 * Milestone 11: Native Audio/Video WebRTC Call Screen with real AudioManager & signaling controls.
 */
@Composable
fun CallScreen(
    vm: SirajViewModel,
    onCallEnded: () -> Unit,
) {
    val palette = LocalSirajPalette.current
    val call by vm.activeCallState.collectAsState()

    val density = LocalDensity.current

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(palette.nightCard),
    ) {
        val containerW = with(density) { maxWidth.toPx() }
        val containerH = with(density) { maxHeight.toPx() }
        val pipW = with(density) { 108.dp.toPx() }
        val pipH = with(density) { 148.dp.toPx() }
        val marginX = with(density) { 16.dp.toPx() }
        val topSafeY = with(density) { 88.dp.toPx() }
        val bottomSafeY = with(density) { 188.dp.toPx() }

        var pipX by remember(containerW) { mutableFloatStateOf((containerW - pipW - marginX).coerceAtLeast(marginX)) }
        var pipY by remember { mutableFloatStateOf(topSafeY) }
        val animPipOffset by animateIntOffsetAsState(
            targetValue = IntOffset(pipX.roundToInt(), pipY.roundToInt()),
            animationSpec = spring(dampingRatio = Spring.DampingRatioLowBouncy, stiffness = 360f),
            label = "magneticPipSnap",
        )

        if (call.callType == CallType.VIDEO && call.remoteVideoActive) {
            SirajVideoSurfaceView(
                engine = vm.callEngine,
                isLocal = false,
                modifier = Modifier.fillMaxSize(),
            )
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.28f)),
            )
        }

        if (call.callType == CallType.VIDEO && call.cameraEnabled) {
            Surface(
                shape = RoundedCornerShape(18.dp),
                border = BorderStroke(1.5.dp, palette.primary.copy(alpha = 0.78f)),
                modifier = Modifier
                    .offset { animPipOffset }
                    .size(width = 108.dp, height = 148.dp)
                    .clip(RoundedCornerShape(18.dp))
                    .pointerInput(containerW, containerH) {
                        detectDragGestures(
                            onDragEnd = {
                                val snapped = SirajPipSnapMath.snapToNearestCorner(
                                    x = pipX, y = pipY,
                                    containerWidth = containerW, containerHeight = containerH,
                                    pipWidth = pipW, pipHeight = pipH,
                                    marginX = marginX, topSafeY = topSafeY, bottomSafeY = bottomSafeY,
                                )
                                pipX = snapped.x
                                pipY = snapped.y
                            },
                            onDrag = { change, dragAmount ->
                                change.consume()
                                val clamped = SirajPipSnapMath.clamp(
                                    x = pipX + dragAmount.x, y = pipY + dragAmount.y,
                                    containerWidth = containerW, containerHeight = containerH,
                                    pipWidth = pipW, pipHeight = pipH,
                                    marginX = marginX, topSafeY = topSafeY, bottomSafeY = bottomSafeY,
                                )
                                pipX = clamped.x
                                pipY = clamped.y
                            },
                        )
                    },
            ) {
                SirajVideoSurfaceView(
                    engine = vm.callEngine,
                    isLocal = true,
                    modifier = Modifier.fillMaxSize(),
                )
            }
        }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.SpaceBetween,
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            StatusChip(
                text = if (call.callType == CallType.VIDEO) "مكالمة فيديو مشفّرة" else "مكالمة صوتية مشفّرة",
                mint = call.phase == CallPhase.CONNECTED,
            )
            Text(
                text = when (call.phase) {
                    CallPhase.DIALING -> "جارٍ الاتصال…"
                    CallPhase.NEGOTIATING -> "جارٍ تأمين المكالمة…"
                    CallPhase.CONNECTED -> "متصل الآن"
                    CallPhase.RECONNECTING -> "جارٍ إعادة الاتصال…"
                    CallPhase.ENDED -> "انتهت المكالمة"
                    CallPhase.IDLE -> "جاهز"
                },
                style = MaterialTheme.typography.bodySmall,
                color = palette.nightMuted,
            )
        }

        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            CallVoiceHaloCanvas(
                active = call.phase == CallPhase.CONNECTED || call.phase == CallPhase.DIALING || call.phase == CallPhase.NEGOTIATING,
            ) {
                AvatarBadge(name = call.peerName.ifBlank { "سراج" }, colorHex = 0xFFD97706L, size = 104.dp)
            }
            Text(
                text = call.peerName.ifBlank { "مكالمة سراج" },
                style = MaterialTheme.typography.headlineMedium,
                color = palette.nightText,
            )
            if (call.peerHandle.isNotBlank()) {
                Text(call.peerHandle, style = MaterialTheme.typography.bodyMedium, color = palette.nightMuted)
            }
            Text(
                text = SirajCallEngine.formatCallDuration(call.elapsedSeconds),
                style = MaterialTheme.typography.titleLarge,
                fontFamily = FontFamily.Monospace,
                color = palette.primary,
            )
            if (call.statusNote.isNotBlank()) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = palette.surface.copy(alpha = 0.3f),
                    border = BorderStroke(1.dp, palette.border),
                ) {
                    Text(
                        text = call.statusNote,
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.nightMuted,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                    )
                }
            }
            call.error?.let { err ->
                Text(err, color = palette.danger, style = MaterialTheme.typography.bodySmall, textAlign = TextAlign.Center)
            }
        }

        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(20.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly,
            ) {
                CallControlTile(
                    icon = if (call.muted) Icons.Rounded.MicOff else Icons.Rounded.Mic,
                    label = if (call.muted) "مكتوم" else "الميكروفون",
                    active = call.muted,
                    onClick = { vm.callEngine.toggleMute() },
                )
                CallControlTile(
                    icon = if (call.speakerOn) Icons.Rounded.VolumeUp else Icons.Rounded.VolumeOff,
                    label = if (call.speakerOn) "مكبّر الصوت" else "سماعة الأذن",
                    active = call.speakerOn,
                    onClick = { vm.callEngine.toggleSpeaker() },
                )
                if (call.callType == CallType.VIDEO) {
                    CallControlTile(
                        icon = if (call.cameraEnabled) Icons.Rounded.Videocam else Icons.Rounded.VideocamOff,
                        label = if (call.cameraEnabled) "الكاميرا" else "مغلقة",
                        active = !call.cameraEnabled,
                        onClick = { vm.callEngine.toggleCamera() },
                    )
                    if (call.cameraEnabled) {
                        CallControlTile(
                            icon = Icons.Rounded.Cameraswitch,
                            label = "تبديل",
                            active = false,
                            onClick = { vm.callEngine.switchCamera() },
                        )
                    }
                }
            }

            Surface(
                onClick = {
                    vm.endActiveCall()
                    onCallEnded()
                },
                shape = CircleShape,
                color = palette.danger,
                modifier = Modifier.size(68.dp),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(Icons.Rounded.CallEnd, contentDescription = "إنهاء المكالمة", tint = Color.White, modifier = Modifier.size(30.dp))
                }
            }
            Spacer(Modifier.height(4.dp))
        }
    }
    }
}

@Composable
private fun SirajVideoSurfaceView(
    engine: SirajCallEngine,
    isLocal: Boolean,
    modifier: Modifier = Modifier,
) {
    DisposableEffect(isLocal) {
        onDispose {
            if (isLocal) engine.attachLocalVideoSink(null) else engine.attachRemoteVideoSink(null)
        }
    }
    AndroidView(
        modifier = modifier,
        factory = { ctx ->
            SurfaceViewRenderer(ctx).apply {
                val egl = engine.eglContext()
                if (egl != null) {
                    runCatching {
                        init(egl, null)
                        setScalingType(RendererCommon.ScalingType.SCALE_ASPECT_FILL)
                        setEnableHardwareScaler(true)
                        setMirror(isLocal)
                        setZOrderMediaOverlay(isLocal)
                    }
                }
                if (isLocal) engine.attachLocalVideoSink(this) else engine.attachRemoteVideoSink(this)
            }
        },
        onRelease = { view ->
            if (isLocal) engine.attachLocalVideoSink(null) else engine.attachRemoteVideoSink(null)
            runCatching { view.release() }
        },
    )
}

@Composable
private fun CallControlTile(
    icon: ImageVector,
    label: String,
    active: Boolean,
    onClick: () -> Unit,
) {
    val palette = LocalSirajPalette.current
    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Surface(
            onClick = onClick,
            shape = CircleShape,
            color = if (active) palette.primary else palette.surface.copy(alpha = 0.25f),
            border = BorderStroke(1.dp, palette.border),
            modifier = Modifier.size(58.dp),
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = icon,
                    contentDescription = label,
                    tint = if (active) palette.primaryInk else palette.nightText,
                    modifier = Modifier.size(24.dp),
                )
            }
        }
        Text(label, style = MaterialTheme.typography.labelSmall, color = palette.nightMuted)
    }
}

/**
 * Full-screen incoming call ringing overlay shown over any active screen when a peer calls.
 */
@Composable
fun IncomingCallOverlay(
    offer: IncomingCallOffer,
    onAccept: () -> Unit,
    onDecline: () -> Unit,
) {
    val palette = LocalSirajPalette.current
    Dialog(
        onDismissRequest = {},
        properties = DialogProperties(
            dismissOnBackPress = false,
            dismissOnClickOutside = false,
            usePlatformDefaultWidth = false,
        ),
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(palette.nightCard)
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(28.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                StatusChip(
                    text = if (offer.callType == CallType.VIDEO) "مكالمة فيديو واردة" else "مكالمة صوتية واردة",
                    mint = true,
                )
                Text("يرنّ الآن…", style = MaterialTheme.typography.bodyMedium, color = palette.nightMuted)
            }

            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
                AvatarBadge(name = offer.callerName, colorHex = 0xFF10B981L, size = 108.dp)
                Text(offer.callerName, style = MaterialTheme.typography.headlineMedium, color = palette.nightText)
                if (offer.callerHandle.isNotBlank()) {
                    Text(offer.callerHandle, style = MaterialTheme.typography.bodyMedium, color = palette.nightMuted)
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 16.dp),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Surface(
                        onClick = onDecline,
                        shape = CircleShape,
                        color = palette.danger,
                        modifier = Modifier.size(68.dp),
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(Icons.Rounded.CallEnd, contentDescription = "رفض", tint = Color.White, modifier = Modifier.size(30.dp))
                        }
                    }
                    Text("رفض", style = MaterialTheme.typography.labelLarge, color = palette.nightText)
                }

                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Surface(
                        onClick = onAccept,
                        shape = CircleShape,
                        color = palette.mint,
                        modifier = Modifier.size(68.dp),
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = if (offer.callType == CallType.VIDEO) Icons.Rounded.Videocam else Icons.Rounded.Call,
                                contentDescription = "رد",
                                tint = palette.primaryInk,
                                modifier = Modifier.size(30.dp),
                            )
                        }
                    }
                    Text("رد الآن", style = MaterialTheme.typography.labelLarge, color = palette.nightText)
                }
            }
        }
    }
}

/**
 * Sarcastic Arabic popup displayed after >3 repeated screenshot attempts.
 */
@Composable
fun ScreenshotRoastDialog(
    event: ScreenshotRoastEvent,
    onDismiss: () -> Unit,
) {
    val palette = LocalSirajPalette.current
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = palette.surface,
        title = {
            Text(
                "كشفناك! محاولة سكرين شوت #${event.attemptNumber} 😏",
                style = MaterialTheme.typography.titleLarge,
                color = palette.primary,
            )
        },
        text = {
            Text(
                event.message,
                style = MaterialTheme.typography.bodyLarge,
                color = palette.text,
            )
        },
        confirmButton = {
            Button(
                onClick = onDismiss,
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(containerColor = palette.primary, contentColor = palette.primaryInk),
            ) {
                Text("خلاص بطّلت 😅")
            }
        },
    )
}
