package com.app.sirajmessenger.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.app.sirajmessenger.data.model.ChatThread
import com.app.sirajmessenger.data.model.RebornBubbleNote
import com.app.sirajmessenger.data.model.RebornChatTheme
import com.app.sirajmessenger.data.model.RebornMessageEffect
import com.app.sirajmessenger.data.model.RebornPollTally
import com.app.sirajmessenger.ui.theme.LocalSirajPalette
import com.app.sirajmessenger.ui.theme.LocalSirajStrings

fun RebornChatTheme.gradientBrush(): Brush = Brush.linearGradient(
    colors = listOf(Color(startColorHex), Color(endColorHex)),
)

fun RebornChatTheme.accentColor(): Color = Color(accentHex)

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
    var revealed by remember(effect, text) {
        mutableStateOf(effect != RebornMessageEffect.GIFT_WRAP && effect != RebornMessageEffect.SPOILER)
    }

    when {
        effect == RebornMessageEffect.GIFT_WRAP && !revealed -> {
            Surface(
                onClick = { revealed = true },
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
                            text = "اضغط لفتح المفاجأة",
                            style = MaterialTheme.typography.bodySmall,
                            color = Color.White.copy(alpha = 0.88f),
                        )
                    }
                }
            }
        }

        effect == RebornMessageEffect.SPOILER && !revealed -> {
            Surface(
                onClick = { revealed = true },
                shape = RoundedCornerShape(16.dp),
                color = if (fromMe) Color.White.copy(alpha = 0.16f) else palette.elevated,
                border = BorderStroke(1.dp, if (fromMe) Color.White.copy(alpha = 0.35f) else palette.border),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.VisibilityOff,
                        contentDescription = null,
                        tint = if (fromMe) Color.White else palette.primary,
                        modifier = Modifier.size(16.dp),
                    )
                    Text(
                        text = "رسالة مموّهة — اضغط للكشف",
                        style = MaterialTheme.typography.bodySmall,
                        color = if (fromMe) Color.White else palette.text,
                    )
                }
            }
        }

        else -> {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                val badge = when (effect) {
                    RebornMessageEffect.GIFT_WRAP -> "🎁 هدية مفتوحة"
                    RebornMessageEffect.SPOILER -> "👁️ تم الكشف"
                    RebornMessageEffect.FIRE -> "🔥 تأثير نار"
                    RebornMessageEffect.HEARTS -> "❤️ تأثير قلوب"
                    RebornMessageEffect.CONFETTI -> "🎉 احتفال"
                    RebornMessageEffect.NONE -> if (isVanish) "👻 متلاشية" else ""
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
 * Messenger-grade Chat Composer with Per-Chat Gradient Send, Quick Reaction Emoji (Tap & Long-Press Burst),
 * Effect selector strip (Gift Wrap / Spoiler / Fire / Hearts / Confetti), and Vanish Mode styling.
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
    onOpenTools: () -> Unit,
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
            .padding(horizontal = 10.dp, vertical = 8.dp),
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
                        .padding(bottom = 8.dp),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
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
                            modifier = Modifier.size(30.dp),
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
                    .padding(bottom = 8.dp),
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
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        )
                    }
                }
            }
        }

        Row(
            verticalAlignment = Alignment.Bottom,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            modifier = Modifier.fillMaxWidth(),
        ) {
            // Plus / Poll / Tools button
            IconButton(
                onClick = onOpenTools,
                modifier = Modifier
                    .size(42.dp)
                    .clip(CircleShape)
                    .background(accent.copy(alpha = 0.14f)),
            ) {
                Icon(
                    imageVector = Icons.Rounded.Add,
                    contentDescription = "أدوات المحادثة",
                    tint = accent,
                    modifier = Modifier.size(22.dp),
                )
            }

            // Poll quick button
            IconButton(
                onClick = onOpenPollSheet,
                modifier = Modifier.size(38.dp),
            ) {
                Icon(
                    imageVector = Icons.Rounded.Poll,
                    contentDescription = "استطلاع رأي",
                    tint = accent,
                    modifier = Modifier.size(20.dp),
                )
            }

            // Effects Sparkle button
            IconButton(
                onClick = { showEffectsTray = !showEffectsTray },
                modifier = Modifier.size(38.dp),
            ) {
                Icon(
                    imageVector = Icons.Rounded.AutoAwesome,
                    contentDescription = "تأثيرات الرسالة",
                    tint = if (selectedEffect != RebornMessageEffect.NONE || showEffectsTray) Color(0xFFF59E0B) else accent,
                    modifier = Modifier.size(20.dp),
                )
            }

            OutlinedTextField(
                value = text,
                onValueChange = onTextChange,
                placeholder = {
                    Text(
                        text = if (vanishMode) "رسالة متلاشية 👻..." else strings.composerHint,
                        color = palette.muted,
                        style = MaterialTheme.typography.bodyMedium,
                    )
                },
                maxLines = 4,
                shape = RoundedCornerShape(24.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = accent,
                    unfocusedBorderColor = if (vanishMode) Color(0xFF3B2264) else palette.border,
                    focusedContainerColor = if (vanishMode) Color(0xFF140F24) else palette.background,
                    unfocusedContainerColor = if (vanishMode) Color(0xFF140F24) else palette.background,
                    focusedTextColor = palette.text,
                    unfocusedTextColor = palette.text,
                ),
                modifier = Modifier.weight(1f),
            )

            if (canSend || isEditing) {
                Box(
                    modifier = Modifier
                        .size(46.dp)
                        .clip(CircleShape)
                        .background(if (vanishMode) Brush.linearGradient(listOf(Color(0xFF7C3AED), Color(0xFFEC4899))) else chatTheme.gradientBrush())
                        .clickable { onSend() },
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = if (isEditing) Icons.Rounded.Check else Icons.AutoMirrored.Rounded.Send,
                        contentDescription = "إرسال",
                        tint = Color.White,
                        modifier = Modifier.size(20.dp),
                    )
                }
            } else {
                // Signature Messenger Quick Reaction Emoji Button (Tap = emoji, Long-Press = Giant Burst!)
                Box(
                    modifier = Modifier
                        .size(46.dp)
                        .clip(CircleShape)
                        .background(accent.copy(alpha = 0.14f))
                        .combinedClickable(
                            onClick = onQuickReactionTap,
                            onLongClick = onQuickReactionLongPress,
                        ),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = quickReactionEmoji,
                        fontSize = 22.sp,
                    )
                }
            }
        }
    }
}
