package com.app.sirajmessenger.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Reply
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CardGiftcard
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Poll
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.material.icons.rounded.EmojiEmotions
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.input.pointer.pointerInput
import com.app.sirajmessenger.data.model.ChatMessage
import com.app.sirajmessenger.data.model.ChatThread
import com.app.sirajmessenger.data.model.RebornBubbleNote
import com.app.sirajmessenger.data.model.RebornChatTheme
import com.app.sirajmessenger.data.model.RebornMessageEffect
import com.app.sirajmessenger.data.model.RebornPollTally
import com.app.sirajmessenger.data.model.SirajSpoilerParser
import com.app.sirajmessenger.ui.theme.LocalSirajPalette
import com.app.sirajmessenger.ui.theme.LocalSirajStrings
import kotlinx.coroutines.delay
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

fun RebornChatTheme.gradientBrush(): Brush = Brush.linearGradient(
    colors = listOf(Color(startColorHex), Color(endColorHex)),
)

fun RebornChatTheme.accentColor(): Color = Color(accentHex)

/**
 * Instagram-DM Inspired 60fps Animated Mesh Gradient Chat Theme Backdrop:
 * Softly breathes dual atmospheric color orbs matching the active conversation theme.
 */
@Composable
fun RebornAnimatedMeshBackdrop(
    theme: RebornChatTheme,
    vanishMode: Boolean,
    modifier: Modifier = Modifier,
) {
    val infinite = rememberInfiniteTransition(label = "rebornMeshTheme")
    val drift by infinite.animateFloat(
        initialValue = 0f,
        targetValue = (2.0 * PI).toFloat(),
        animationSpec = infiniteRepeatable(tween(9000, easing = LinearEasing), RepeatMode.Restart),
        label = "meshDrift",
    )
    val c1 = if (vanishMode) Color(0xFF6D28D9) else Color(theme.startColorHex)
    val c2 = if (vanishMode) Color(0xFF9333EA) else Color(theme.endColorHex)

    Canvas(modifier = modifier.fillMaxSize()) {
        val orb1 = Offset(
            x = size.width * (0.22f + 0.14f * cos(drift)),
            y = size.height * (0.24f + 0.08f * sin(drift)),
        )
        val orb2 = Offset(
            x = size.width * (0.78f - 0.14f * sin(drift)),
            y = size.height * (0.74f - 0.08f * cos(drift)),
        )
        val radius = size.maxDimension * 0.56f
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(c1.copy(alpha = if (vanishMode) 0.16f else 0.09f), Color.Transparent),
                center = orb1,
                radius = radius,
            ),
            radius = radius,
            center = orb1,
        )
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(c2.copy(alpha = if (vanishMode) 0.14f else 0.08f), Color.Transparent),
                center = orb2,
                radius = radius,
            ),
            radius = radius,
            center = orb2,
        )
    }
}

/**
 * Messenger signature Active Now + 24h Floating Thought Bubble Notes rail at the top of Chats.
 */
@Composable
fun ActiveNowAndBubbleNotesRail(
    myName: String,
    myNote: RebornBubbleNote?,
    chats: List<ChatThread>,
    notesByHandle: Map<String, RebornBubbleNote>,
    nicknameForChat: (String) -> String,
    onEditMyNote: () -> Unit,
    onOpenChat: (ChatThread) -> Unit,
) {
    val palette = LocalSirajPalette.current
    LazyRow(
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(14.dp),
        modifier = Modifier.fillMaxWidth(),
    ) {
        // 1. User's own Bubble Note tile ("ملاحظتك")
        item(key = "__my_note__") {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier
                    .width(76.dp)
                    .clickable(onClick = onEditMyNote),
            ) {
                Box(contentAlignment = Alignment.TopCenter, modifier = Modifier.height(82.dp)) {
                    // Avatar centered lower so thought bubble floats cleanly above
                    Box(
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .size(56.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(56.dp)
                                .clip(CircleShape)
                                .background(
                                    Brush.linearGradient(
                                        listOf(Color(0xFF0084FF), Color(0xFF7C3AED)),
                                    ),
                                )
                                .border(2.dp, palette.background, CircleShape),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = myName.trim().take(1).ifBlank { "س" },
                                color = Color.White,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                            )
                        }
                        Box(
                            modifier = Modifier
                                .align(Alignment.BottomEnd)
                                .size(20.dp)
                                .clip(CircleShape)
                                .background(palette.surface)
                                .border(1.5.dp, palette.border, CircleShape),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Add,
                                contentDescription = "إضافة ملاحظة",
                                tint = palette.primary,
                                modifier = Modifier.size(14.dp),
                            )
                        }
                    }

                    // Floating 24h Thought Bubble Pill
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = palette.elevated,
                        border = BorderStroke(1.dp, if (myNote != null) palette.primary.copy(alpha = 0.55f) else palette.border),
                        shadowElevation = 3.dp,
                        modifier = Modifier
                            .align(Alignment.TopCenter)
                            .widthIn(max = 76.dp),
                    ) {
                        Text(
                            text = if (myNote != null) "${myNote.moodEmoji} ${myNote.text}" else "فكرة؟",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (myNote != null) palette.text else palette.muted,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 4.dp),
                        )
                    }
                }
                Spacer(Modifier.height(4.dp))
                Text(
                    text = "ملاحظتك",
                    style = MaterialTheme.typography.labelSmall,
                    color = palette.muted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }

        // 2. Active Chats with Green Presence Dot & Optional Floating Bubble Note
        items(chats.take(12), key = { "active_${it.id}" }) { chat ->
            val note = notesByHandle[chat.handle]
            val display = nicknameForChat(chat.id).ifBlank { chat.name }
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier
                    .width(74.dp)
                    .clickable { onOpenChat(chat) },
            ) {
                Box(contentAlignment = Alignment.TopCenter, modifier = Modifier.height(82.dp)) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .size(58.dp),
                    ) {
                        // Pulse story ring around active peers
                        Box(
                            modifier = Modifier
                                .size(58.dp)
                                .clip(CircleShape)
                                .border(
                                    width = 2.dp,
                                    brush = Brush.linearGradient(
                                        listOf(Color(0xFF0084FF), Color(0xFF7C3AED), Color(0xFFEC4899)),
                                    ),
                                    shape = CircleShape,
                                )
                                .padding(3.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            AvatarBadge(
                                name = display,
                                colorHex = chat.avatarColorHex,
                                size = 50.dp,
                            )
                        }
                        // Signature Messenger green Active Now dot
                        Box(
                            modifier = Modifier
                                .align(Alignment.BottomEnd)
                                .size(15.dp)
                                .clip(CircleShape)
                                .background(Color(0xFF22C55E))
                                .border(2.5.dp, palette.background, CircleShape),
                        )
                    }

                    if (note != null) {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = palette.surface,
                            border = BorderStroke(1.dp, palette.border),
                            shadowElevation = 3.dp,
                            modifier = Modifier
                                .align(Alignment.TopCenter)
                                .widthIn(max = 74.dp),
                        ) {
                            Text(
                                text = "${note.moodEmoji} ${note.text}",
                                style = MaterialTheme.typography.labelSmall,
                                color = palette.text,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 3.dp),
                            )
                        }
                    }
                }
                Spacer(Modifier.height(4.dp))
                Text(
                    text = display,
                    style = MaterialTheme.typography.labelSmall,
                    color = palette.text,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    textAlign = TextAlign.Center,
                )
            }
        }
    }
}

/**
 * Messenger's tiny circular peer avatar under the last read outgoing message.
 */
@Composable
fun SeenPeerAvatarDot(
    peerName: String,
    avatarColorHex: Long,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .size(16.dp)
            .clip(CircleShape)
            .background(Color(avatarColorHex)),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = peerName.trim().take(1).ifBlank { "س" },
            color = Color.White,
            fontSize = 8.5.sp,
            fontWeight = FontWeight.Bold,
        )
    }
}

/**
 * Interactive Gift Wrap / Spoiler / Fire / Hearts / Confetti message effect bubble.
 */
@Composable
fun RebornEffectBubbleContent(
    effect: RebornMessageEffect,
    text: String,
    fromMe: Boolean,
    theme: RebornChatTheme,
    isVanish: Boolean,
) {
    val palette = LocalSirajPalette.current
    val haptic = LocalHapticFeedback.current
    var revealed by remember(effect, text) {
        mutableStateOf(effect != RebornMessageEffect.GIFT_WRAP && effect != RebornMessageEffect.SPOILER)
    }
    val hasParticles = effect == RebornMessageEffect.HEARTS ||
        effect == RebornMessageEffect.CONFETTI ||
        effect == RebornMessageEffect.FIRE ||
        (effect == RebornMessageEffect.GIFT_WRAP && revealed)
    val infinite = rememberInfiniteTransition(label = "rebornParticles")
    val particlePhase by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(2600, easing = LinearEasing), RepeatMode.Restart),
        label = "particleCycle",
    )

    when {
        effect == RebornMessageEffect.GIFT_WRAP && !revealed -> {
            Surface(
                onClick = {
                    revealed = true
                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                },
                shape = RoundedCornerShape(18.dp),
                color = Color.Transparent,
                border = BorderStroke(1.5.dp, Color(0xFFF59E0B)),
                modifier = Modifier
                    .clip(RoundedCornerShape(18.dp))
                    .background(
                        Brush.linearGradient(
                            listOf(Color(0xFF7C3AED), Color(0xFFEC4899), Color(0xFFF59E0B)),
                        ),
                    ),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.CardGiftcard,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(22.dp),
                    )
                    Column {
                        Text(
                            text = "رسالة هدية مغلّفة 🎁",
                            style = MaterialTheme.typography.labelLarge,
                            color = Color.White,
                        )
                        Text(
                            text = "اضغط لفك الشريط وفتح المفاجأة",
                            style = MaterialTheme.typography.bodySmall,
                            color = Color.White.copy(alpha = 0.88f),
                        )
                    }
                }
            }
        }

        effect == RebornMessageEffect.SPOILER -> {
            SpoilerParticleVeil(
                secretText = text,
                textColor = if (fromMe) Color.White else palette.text,
                particleColor = if (fromMe) Color.White else theme.accentColor(),
            )
        }

        else -> {
            Box {
                if (hasParticles) {
                    Canvas(modifier = Modifier.matchParentSize()) {
                        val paletteColors = when (effect) {
                            RebornMessageEffect.FIRE -> listOf(Color(0xFFF97316), Color(0xFFFACC15), Color(0xFFEF4444))
                            RebornMessageEffect.HEARTS -> listOf(Color(0xFFFB7185), Color(0xFFEC4899), Color(0xFFF43F5E))
                            else -> listOf(Color(0xFFFACC15), Color(0xFF38BDF8), Color(0xFFA855F7), Color(0xFF34D399))
                        }
                        for (i in 0 until 14) {
                            val t = (particlePhase + i * 0.09f) % 1f
                            val px = size.width * ((i * 29 + 11) % 92 + 4) / 100f + sin(t * 6.28f + i) * 6f
                            val py = size.height * (1f - t)
                            val alpha = (1f - abs(t - 0.5f) * 2f).coerceIn(0f, 0.7f)
                            drawCircle(
                                color = paletteColors[i % paletteColors.size].copy(alpha = alpha),
                                radius = (2.2f + (i % 3) * 1.1f),
                                center = Offset(px.coerceIn(3f, size.width - 3f), py.coerceIn(3f, size.height - 3f)),
                            )
                        }
                    }
                }
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    val badge = when (effect) {
                        RebornMessageEffect.GIFT_WRAP -> "🎁 هدية مفتوحة"
                        RebornMessageEffect.SPOILER -> "👁️ تم الكشف"
                        RebornMessageEffect.FIRE -> "🔥 تأثير نار حي"
                        RebornMessageEffect.HEARTS -> "❤️ تأثير قلوب حية"
                        RebornMessageEffect.CONFETTI -> "🎉 احتفال حي"
                        RebornMessageEffect.NONE -> if (isVanish) "⚠️ إخفاء محلي فقط (غير محذوف)" else ""
                    }
                    if (badge.isNotBlank()) {
                        Text(
                            text = badge,
                            style = MaterialTheme.typography.labelSmall,
                            color = if (fromMe) Color.White.copy(alpha = 0.86f) else theme.accentColor(),
                        )
                    }
                    Text(
                        text = text,
                        style = MaterialTheme.typography.bodyLarge,
                        color = if (fromMe) Color.White else palette.text,
                    )
                }
            }
        }
    }
}

/**
 * Interactive Messenger-style In-Chat Poll Card with animated vote percentage bars.
 */
@Composable
fun RebornPollCard(
    tally: RebornPollTally,
    theme: RebornChatTheme,
    onVote: (Int, String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val palette = LocalSirajPalette.current
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = palette.surface,
        border = BorderStroke(1.dp, theme.accentColor().copy(alpha = 0.45f)),
        shadowElevation = 2.dp,
        modifier = modifier.widthIn(min = 240.dp, max = 310.dp),
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Icon(
                    imageVector = Icons.Rounded.Poll,
                    contentDescription = null,
                    tint = theme.accentColor(),
                    modifier = Modifier.size(18.dp),
                )
                Text(
                    text = "استطلاع رأي تفاعلي",
                    style = MaterialTheme.typography.labelMedium,
                    color = theme.accentColor(),
                )
            }

            Text(
                text = tally.poll.question,
                style = MaterialTheme.typography.titleMedium,
                color = palette.text,
            )

            tally.poll.options.forEachIndexed { idx, opt ->
                val count = tally.countsByOption.getOrElse(idx) { 0 }
                val frac = if (tally.totalVotes > 0) count.toFloat() / tally.totalVotes.toFloat() else 0f
                val animatedFrac by animateFloatAsState(targetValue = frac, label = "pollFrac$idx")
                val selected = tally.myVotedIndex == idx

                Surface(
                    onClick = { onVote(idx, opt) },
                    shape = RoundedCornerShape(14.dp),
                    color = palette.elevated,
                    border = BorderStroke(
                        width = if (selected) 1.5.dp else 1.dp,
                        color = if (selected) theme.accentColor() else palette.border,
                    ),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Box(modifier = Modifier.fillMaxWidth()) {
                        if (animatedFrac > 0f) {
                            Box(modifier = Modifier.matchParentSize()) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxHeight()
                                        .fillMaxWidth(animatedFrac)
                                        .background(theme.accentColor().copy(alpha = if (selected) 0.24f else 0.12f)),
                                )
                            }
                        }
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                modifier = Modifier.weight(1f),
                            ) {
                                if (selected) {
                                    Icon(
                                        imageVector = Icons.Rounded.CheckCircle,
                                        contentDescription = null,
                                        tint = theme.accentColor(),
                                        modifier = Modifier.size(16.dp),
                                    )
                                }
                                Text(
                                    text = opt,
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                    color = palette.text,
                                )
                            }
                            Text(
                                text = "${(frac * 100).toInt()}% ($count)",
                                style = MaterialTheme.typography.labelSmall,
                                color = if (selected) theme.accentColor() else palette.muted,
                            )
                        }
                    }
                }
            }

            Text(
                text = "إجمالي الأصوات: ${tally.totalVotes} · اضغط على أي خيار للتصويت",
                style = MaterialTheme.typography.labelSmall,
                color = palette.muted,
            )
        }
    }
}

/**
 * Authentic 1:1 Facebook Messenger Message Row:
 * - Outgoing bubbles ALWAYS painted in the conversation's live gradient (`chatTheme.gradientBrush()`)
 * - Tight stacked grouping corners (20dp outer, 4dp inner-stacked)
 * - Peer's 28dp circular avatar shown ONLY beside the last incoming message of a group
 * - Floating pill reaction badge overlapped cleanly on the bottom corner
 * - Double-tap to instantly react, long-press for actions, swipe horizontally to reply
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun MessengerBubbleRow(
    message: ChatMessage,
    chatTheme: RebornChatTheme,
    peerName: String,
    peerAvatarColorHex: Long,
    vanishMode: Boolean,
    groupedWithPrev: Boolean,
    groupedWithNext: Boolean,
    onDoubleTapReact: () -> Unit,
    onLongPress: () -> Unit,
    onSwipeReply: () -> Unit,
    onReactionTap: (String) -> Unit,
) {
    val palette = LocalSirajPalette.current
    val fromMe = message.fromMe
    val topPad = if (groupedWithPrev) 2.dp else 7.dp
    val bottomPad = if (message.reactions.isNotEmpty()) 12.dp else if (groupedWithNext) 2.dp else 6.dp

    val bubbleShape = if (fromMe) {
        RoundedCornerShape(
            topStart = 20.dp,
            bottomStart = 20.dp,
            topEnd = if (groupedWithPrev) 5.dp else 20.dp,
            bottomEnd = if (groupedWithNext) 5.dp else 20.dp,
        )
    } else {
        RoundedCornerShape(
            topEnd = 20.dp,
            bottomEnd = 20.dp,
            topStart = if (groupedWithPrev) 5.dp else 20.dp,
            bottomStart = if (groupedWithNext) 5.dp else 20.dp,
        )
    }

    val haptic = LocalHapticFeedback.current
    var dragAccum by remember(message.id) { mutableFloatStateOf(0f) }
    var crossedSwipe by remember(message.id) { mutableStateOf(false) }
    var showHeartBurst by remember(message.id) { mutableStateOf(false) }
    val animatedSlide by animateFloatAsState(
        targetValue = dragAccum,
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = 420f),
        label = "rebornSwipeSlide",
    )
    val burstScale by animateFloatAsState(
        targetValue = if (showHeartBurst) 1.35f else 0f,
        animationSpec = spring(dampingRatio = 0.5f, stiffness = 360f),
        label = "heartBurstScale",
    )
    LaunchedEffect(showHeartBurst) {
        if (showHeartBurst) {
            delay(520L)
            showHeartBurst = false
        }
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = topPad, bottom = bottomPad)
            .offset { IntOffset(animatedSlide.roundToInt(), 0) }
            .pointerInput(message.id) {
                detectHorizontalDragGestures(
                    onHorizontalDrag = { _, dragAmount ->
                        dragAccum = (dragAccum + dragAmount * 0.62f).coerceIn(-84f, 84f)
                        if (abs(dragAccum) > 64f && !crossedSwipe) {
                            crossedSwipe = true
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        }
                    },
                    onDragEnd = {
                        if (abs(dragAccum) > 64f) onSwipeReply()
                        dragAccum = 0f
                        crossedSwipe = false
                    },
                    onDragCancel = {
                        dragAccum = 0f
                        crossedSwipe = false
                    },
                )
            },
        horizontalArrangement = if (fromMe) Arrangement.End else Arrangement.Start,
        verticalAlignment = Alignment.Bottom,
    ) {
        // Signature Messenger 28dp peer avatar ONLY on last incoming message of a consecutive group!
        if (!fromMe) {
            if (!groupedWithNext) {
                AvatarBadge(name = peerName, colorHex = peerAvatarColorHex, size = 28.dp)
            } else {
                Spacer(Modifier.width(28.dp))
            }
            Spacer(Modifier.width(7.dp))
        }

        Box(modifier = Modifier.widthIn(max = 282.dp)) {
            Column(
                horizontalAlignment = if (fromMe) Alignment.End else Alignment.Start,
            ) {
                // Reply quoted pill floating cleanly above bubble (authentic Messenger style)
                val rep = message.replyTo
                if (rep != null) {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = if (vanishMode) Color(0xFF1A1230) else palette.elevated,
                        modifier = Modifier.padding(bottom = 3.dp),
                    ) {
                        Text(
                            text = "↩ ${rep.text}",
                            style = MaterialTheme.typography.bodySmall,
                            color = palette.muted,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                        )
                    }
                }

                Box(
                    modifier = Modifier
                        .clip(bubbleShape)
                        .background(
                            when {
                                fromMe && vanishMode -> SolidColor(Color(0xFF5B21B6))
                                fromMe -> chatTheme.gradientBrush()
                                vanishMode -> SolidColor(Color(0xFF1B1330))
                                else -> SolidColor(palette.theirBubble)
                            },
                        )
                        .combinedClickable(
                            onClick = {},
                            onDoubleClick = {
                                showHeartBurst = true
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onDoubleTapReact()
                            },
                            onLongClick = onLongPress,
                        )
                        .padding(horizontal = 14.dp, vertical = 9.dp),
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        val inlineSpoiler = remember(message.text) { SirajSpoilerParser.parse(message.text) }
                        if (inlineSpoiler.isSpoiler) {
                            SpoilerParticleVeil(
                                secretText = inlineSpoiler.content,
                                textColor = if (fromMe || vanishMode) Color.White else palette.text,
                                particleColor = if (fromMe || vanishMode) Color.White else chatTheme.accentColor(),
                            )
                        } else {
                            Text(
                                text = message.text,
                                style = MaterialTheme.typography.bodyLarge,
                                color = if (fromMe || vanishMode) Color.White else palette.text,
                            )
                        }
                        if (message.editedAtMs != null) {
                            Text(
                                text = "معدّلة",
                                style = MaterialTheme.typography.labelSmall,
                                color = if (fromMe) Color.White.copy(alpha = 0.72f) else palette.muted,
                            )
                        }
                    }
                    if (burstScale > 0.05f) {
                        Text(
                            text = "❤️",
                            fontSize = 26.sp,
                            modifier = Modifier
                                .align(Alignment.Center)
                                .graphicsLayer {
                                    scaleX = burstScale
                                    scaleY = burstScale
                                },
                        )
                    }
                }
            }

            // Floating Messenger Reaction Pill overlapped on bottom corner
            if (message.reactions.isNotEmpty()) {
                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = palette.surface,
                    border = BorderStroke(1.5.dp, palette.background),
                    shadowElevation = 2.dp,
                    modifier = Modifier
                        .align(if (fromMe) Alignment.BottomStart else Alignment.BottomEnd)
                        .offset(y = 10.dp),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                        horizontalArrangement = Arrangement.spacedBy(2.dp),
                    ) {
                        message.reactions.distinct().take(4).forEach { emoji ->
                            Text(
                                text = emoji,
                                fontSize = 12.sp,
                                modifier = Modifier.clickable { onReactionTap(emoji) },
                            )
                        }
                    }
                }
            }
        }
    }
}

/**
 * Authentic 1:1 Single-Row Facebook Messenger Bottom Composer:
 * [+] (Schedule/ViewOnce/Location/Contact/Poll) · [Image] · [Mic] · [Pill "رسالة..." + Stickers/Templates inside] · [Quick Reaction 👍 OR Gradient Send]
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun RebornMessengerComposer(
    text: String,
    onTextChange: (String) -> Unit,
    chatTheme: RebornChatTheme,
    quickReactionEmoji: String,
    vanishMode: Boolean,
    selectedEffect: RebornMessageEffect,
    onSelectEffect: (RebornMessageEffect) -> Unit,
    replyPreview: String?,
    onClearReply: () -> Unit,
    editingPreview: String?,
    onCancelEdit: () -> Unit,
    onOpenPlusMenu: () -> Unit,
    onPickImage: () -> Unit,
    onStartVoice: () -> Unit,
    onOpenStickersAndReplies: () -> Unit,
    onOpenPollSheet: () -> Unit,
    onSend: () -> Unit,
    onQuickReactionTap: () -> Unit,
    onQuickReactionLongPress: () -> Unit,
) {
    val palette = LocalSirajPalette.current
    val strings = LocalSirajStrings.current
    var showEffectsTray by remember { mutableStateOf(false) }
    val canSend = text.isNotBlank()
    val containerBg = if (vanishMode) Color(0xFF0A0814) else palette.surface
    val accent = if (vanishMode) Color(0xFFA855F7) else chatTheme.accentColor()

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(containerBg)
            .navigationBarsPadding()
            .padding(horizontal = 8.dp, vertical = 6.dp),
    ) {
        val bannerText = editingPreview ?: replyPreview
        val isEditing = editingPreview != null
        AnimatedVisibility(
            visible = bannerText != null,
            enter = fadeIn() + expandVertically(),
            exit = fadeOut() + shrinkVertically(),
        ) {
            if (bannerText != null) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = palette.elevated,
                    border = BorderStroke(1.dp, accent.copy(alpha = 0.4f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 6.dp),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Icon(
                            imageVector = if (isEditing) Icons.Rounded.Edit else Icons.AutoMirrored.Rounded.Reply,
                            contentDescription = null,
                            tint = accent,
                            modifier = Modifier.size(16.dp),
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = if (isEditing) strings.editingMessage else strings.replyingTo,
                                style = MaterialTheme.typography.labelSmall,
                                color = accent,
                            )
                            Text(
                                text = bannerText,
                                style = MaterialTheme.typography.bodySmall,
                                color = palette.muted,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        IconButton(
                            onClick = { if (isEditing) onCancelEdit() else onClearReply() },
                            modifier = Modifier.size(28.dp),
                        ) {
                            Icon(Icons.Rounded.Close, contentDescription = null, tint = palette.muted, modifier = Modifier.size(16.dp))
                        }
                    }
                }
            }
        }

        // Message Effects Tray (Gift Wrap, Spoiler, Fire, Hearts, Confetti)
        AnimatedVisibility(
            visible = showEffectsTray || selectedEffect != RebornMessageEffect.NONE,
            enter = fadeIn() + expandVertically(),
            exit = fadeOut() + shrinkVertically(),
        ) {
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 6.dp),
            ) {
                items(RebornMessageEffect.entries) { eff ->
                    val active = selectedEffect == eff
                    Surface(
                        onClick = {
                            onSelectEffect(eff)
                            if (eff == RebornMessageEffect.NONE) showEffectsTray = false
                        },
                        shape = RoundedCornerShape(999.dp),
                        color = if (active) accent.copy(alpha = 0.22f) else palette.elevated,
                        border = BorderStroke(1.dp, if (active) accent else palette.border),
                    ) {
                        Text(
                            text = if (eff.tag.isNotBlank()) "${eff.tag.substringBefore(" ")} ${eff.labelAr}" else eff.labelAr,
                            style = MaterialTheme.typography.labelSmall,
                            color = if (active) accent else palette.muted,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                        )
                    }
                }
                item {
                    Surface(
                        onClick = onOpenPollSheet,
                        shape = RoundedCornerShape(999.dp),
                        color = palette.elevated,
                        border = BorderStroke(1.dp, accent.copy(alpha = 0.5f)),
                    ) {
                        Text(
                            text = "📊 استطلاع",
                            style = MaterialTheme.typography.labelSmall,
                            color = accent,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                        )
                    }
                }
            }
        }

        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(2.dp),
            modifier = Modifier.fillMaxWidth(),
        ) {
            // 1. Messenger Circle Plus (+) for Schedule / ViewOnce / Location / Contact / Polls
            IconButton(
                onClick = onOpenPlusMenu,
                modifier = Modifier.size(36.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(28.dp)
                        .clip(CircleShape)
                        .background(accent),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Add,
                        contentDescription = "المزيد",
                        tint = Color.White,
                        modifier = Modifier.size(18.dp),
                    )
                }
            }

            if (!canSend) {
                // 2. Gallery Image picker (hides smoothly while typing just like real Messenger!)
                IconButton(onClick = onPickImage, modifier = Modifier.size(36.dp)) {
                    Icon(Icons.Rounded.Image, contentDescription = "صورة", tint = accent, modifier = Modifier.size(22.dp))
                }
                // 3. Voice Memo Mic
                IconButton(onClick = onStartVoice, modifier = Modifier.size(36.dp)) {
                    Icon(Icons.Rounded.Mic, contentDescription = "صوتية", tint = accent, modifier = Modifier.size(22.dp))
                }
            } else {
                // While typing: show Sparkle Effects button right next to input (just like Messenger!)
                IconButton(onClick = { showEffectsTray = !showEffectsTray }, modifier = Modifier.size(36.dp)) {
                    Icon(
                        imageVector = Icons.Rounded.AutoAwesome,
                        contentDescription = "تأثيرات الرسالة",
                        tint = if (selectedEffect != RebornMessageEffect.NONE || showEffectsTray) Color(0xFFF59E0B) else accent,
                        modifier = Modifier.size(21.dp),
                    )
                }
            }

            // 4. Messenger Soft Pill Text Input with inside-pill Stickers & Quick Replies button
            OutlinedTextField(
                value = text,
                onValueChange = onTextChange,
                placeholder = {
                    Text(
                        text = if (vanishMode) "رسالة متلاشية..." else strings.composerHint,
                        color = palette.muted,
                        style = MaterialTheme.typography.bodyMedium,
                    )
                },
                trailingIcon = {
                    IconButton(onClick = onOpenStickersAndReplies, modifier = Modifier.size(32.dp)) {
                        Icon(
                            imageVector = Icons.Rounded.EmojiEmotions,
                            contentDescription = "ملصقات وردود سريعة",
                            tint = accent,
                            modifier = Modifier.size(21.dp),
                        )
                    }
                },
                maxLines = 4,
                shape = RoundedCornerShape(24.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = Color.Transparent,
                    unfocusedBorderColor = Color.Transparent,
                    focusedContainerColor = if (vanishMode) Color(0xFF18112B) else palette.elevated,
                    unfocusedContainerColor = if (vanishMode) Color(0xFF18112B) else palette.elevated,
                    focusedTextColor = if (vanishMode) Color.White else palette.text,
                    unfocusedTextColor = if (vanishMode) Color.White else palette.text,
                ),
                modifier = Modifier.weight(1f),
            )

            Spacer(Modifier.width(4.dp))

            // 5. Gradient Send OR Signature Quick Reaction Emoji (Tap = Send, Long-Press = Giant Burst!)
            if (canSend || isEditing) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(
                            if (vanishMode) Brush.linearGradient(listOf(Color(0xFF7C3AED), Color(0xFFEC4899)))
                            else chatTheme.gradientBrush(),
                        )
                        .clickable { onSend() },
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = if (isEditing) Icons.Rounded.Check else Icons.AutoMirrored.Rounded.Send,
                        contentDescription = "إرسال",
                        tint = Color.White,
                        modifier = Modifier.size(19.dp),
                    )
                }
            } else {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .combinedClickable(
                            onClick = onQuickReactionTap,
                            onLongClick = onQuickReactionLongPress,
                        ),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(text = quickReactionEmoji, fontSize = 24.sp)
                }
            }
        }
    }
}
