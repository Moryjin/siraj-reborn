package com.app.sirajmessenger.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Reply
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DoneAll
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.app.sirajmessenger.data.model.ChatMessage
import com.app.sirajmessenger.data.model.MessageDeliveryStatus
import com.app.sirajmessenger.ui.theme.LocalSirajPalette
import com.app.sirajmessenger.ui.theme.LocalSirajRadii
import com.app.sirajmessenger.ui.theme.LocalSirajStrings
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * Branded Siraj Splash Screen shown while Room + DataStore hydrate.
 */
@Composable
fun SirajSplashScreen() {
    val palette = LocalSirajPalette.current
    val strings = LocalSirajStrings.current
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(palette.background, palette.surface, palette.background),
                ),
            ),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(14.dp),
            modifier = Modifier.padding(32.dp),
        ) {
            LanternBrandEmblem(size = 92.dp)
            Text(
                text = strings.appName,
                style = MaterialTheme.typography.headlineLarge,
                color = palette.text,
            )
            Text(
                text = strings.splashTagline,
                style = MaterialTheme.typography.bodyMedium,
                color = palette.muted,
                textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(6.dp))
            CircularProgressIndicator(
                modifier = Modifier.size(22.dp),
                strokeWidth = 2.2.dp,
                color = palette.primary,
            )
        }
    }
}

@Composable
fun SirajPrimaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    loading: Boolean = false,
    icon: ImageVector? = null,
) {
    val palette = LocalSirajPalette.current
    val radii = LocalSirajRadii.current
    Button(
        onClick = onClick,
        enabled = enabled && !loading,
        shape = RoundedCornerShape(radii.button),
        colors = ButtonDefaults.buttonColors(
            containerColor = palette.primary,
            contentColor = palette.primaryInk,
        ),
        modifier = modifier
            .fillMaxWidth()
            .height(52.dp),
    ) {
        if (loading) {
            CircularProgressIndicator(
                modifier = Modifier.size(20.dp),
                strokeWidth = 2.dp,
                color = palette.primaryInk,
            )
        } else {
            if (icon != null) {
                Icon(icon, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
            }
            Text(text, style = MaterialTheme.typography.titleMedium)
        }
    }
}

@Composable
fun SirajSecondaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    icon: ImageVector? = null,
    accentColor: Color? = null,
) {
    val palette = LocalSirajPalette.current
    val radii = LocalSirajRadii.current
    val tint = accentColor ?: palette.text
    OutlinedButton(
        onClick = onClick,
        enabled = enabled,
        shape = RoundedCornerShape(radii.button),
        border = BorderStroke(1.dp, accentColor?.copy(alpha = 0.6f) ?: palette.border),
        modifier = modifier
            .fillMaxWidth()
            .height(48.dp),
    ) {
        if (icon != null) {
            Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
        }
        Text(text, color = tint, style = MaterialTheme.typography.labelLarge)
    }
}

@Composable
fun SirajSearchField(
    query: String,
    onQueryChange: (String) -> Unit,
    placeholder: String,
    modifier: Modifier = Modifier,
) {
    val palette = LocalSirajPalette.current
    OutlinedTextField(
        value = query,
        onValueChange = onQueryChange,
        placeholder = { Text(placeholder, color = palette.muted, style = MaterialTheme.typography.bodyMedium) },
        leadingIcon = {
            Icon(Icons.Rounded.Search, contentDescription = null, tint = palette.muted, modifier = Modifier.size(20.dp))
        },
        trailingIcon = {
            if (query.isNotEmpty()) {
                IconButton(onClick = { onQueryChange("") }) {
                    Icon(Icons.Rounded.Close, contentDescription = null, tint = palette.muted, modifier = Modifier.size(18.dp))
                }
            }
        },
        singleLine = true,
        shape = RoundedCornerShape(16.dp),
        colors = OutlinedTextFieldDefaults.colors(
            focusedBorderColor = palette.primary,
            unfocusedBorderColor = palette.border,
            focusedContainerColor = palette.surface,
            unfocusedContainerColor = palette.surface,
            focusedTextColor = palette.text,
            unfocusedTextColor = palette.text,
        ),
        modifier = modifier.fillMaxWidth(),
    )
}

@Composable
fun SirajSectionHeader(
    title: String,
    badge: String? = null,
    modifier: Modifier = Modifier,
) {
    val palette = LocalSirajPalette.current
    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(title, style = MaterialTheme.typography.titleMedium, color = palette.text)
        if (!badge.isNullOrBlank()) {
            StatusChip(text = badge, mint = true)
        }
    }
}

@Composable
fun SirajDateDivider(label: String) {
    val palette = LocalSirajPalette.current
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 8.dp),
        contentAlignment = Alignment.Center,
    ) {
        Surface(
            shape = RoundedCornerShape(99.dp),
            color = palette.elevated,
            border = BorderStroke(1.dp, palette.border),
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = palette.muted,
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp),
            )
        }
    }
}

@Composable
fun SirajPinnedBanner(
    messageText: String,
    pinnedCount: Int,
    onClick: () -> Unit,
) {
    val palette = LocalSirajPalette.current
    val strings = LocalSirajStrings.current
    Surface(
        onClick = onClick,
        color = palette.surface,
        border = BorderStroke(1.dp, palette.border),
        shape = RoundedCornerShape(14.dp),
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp, vertical = 4.dp),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Box(
                modifier = Modifier
                    .width(3.dp)
                    .height(28.dp)
                    .clip(RoundedCornerShape(99.dp))
                    .background(palette.primary),
            )
            Icon(Icons.Rounded.PushPin, contentDescription = null, tint = palette.primary, modifier = Modifier.size(16.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = if (pinnedCount > 1) "${strings.pinnedLabel} ($pinnedCount)" else strings.pinnedLabel,
                    style = MaterialTheme.typography.labelSmall,
                    color = palette.primary,
                )
                Text(
                    text = messageText,
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.text,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
fun SirajDeliveryStatusIcon(
    status: MessageDeliveryStatus,
    tint: Color,
) {
    val palette = LocalSirajPalette.current
    val (icon, color) = when (status) {
        MessageDeliveryStatus.PENDING -> Icons.Rounded.Schedule to tint.copy(alpha = 0.75f)
        MessageDeliveryStatus.SENT -> Icons.Rounded.Check to tint.copy(alpha = 0.85f)
        MessageDeliveryStatus.DELIVERED -> Icons.Rounded.DoneAll to tint.copy(alpha = 0.85f)
        MessageDeliveryStatus.READ -> Icons.Rounded.DoneAll to palette.mint
        MessageDeliveryStatus.FAILED -> Icons.Rounded.ErrorOutline to palette.danger
    }
    Icon(
        imageVector = icon,
        contentDescription = status.name,
        tint = color,
        modifier = Modifier.size(14.dp),
    )
}

/**
 * Flagship redesigned Siraj message bubble with:
 * - Visual grouping (adaptive directional corners)
 * - Real horizontal swipe-to-reply gesture with spring snap-back
 * - Embedded reply quote stripe, edited label, pin/save badges, reactions & delivery ticks
 */
@OptIn(ExperimentalFoundationApi::class, ExperimentalLayoutApi::class)
@Composable
fun SirajMessageBubble(
    message: ChatMessage,
    groupedWithPrev: Boolean,
    groupedWithNext: Boolean,
    onLongPress: () -> Unit,
    onSwipeReply: () -> Unit,
    onReactionTap: (String) -> Unit,
) {
    val palette = LocalSirajPalette.current
    val strings = LocalSirajStrings.current
    val density = LocalDensity.current
    val thresholdPx = with(density) { 54.dp.toPx() }
    val maxDragPx = with(density) { 74.dp.toPx() }
    var rawDragPx by remember { mutableFloatStateOf(0f) }
    val animatedOffset by animateFloatAsState(
        targetValue = rawDragPx,
        animationSpec = spring(dampingRatio = 0.72f, stiffness = 420f),
        label = "swipeReplyOffset",
    )

    val topCorner = if (groupedWithPrev) 8.dp else 20.dp
    val tailCorner = if (groupedWithNext) 8.dp else 4.dp
    val bubbleShape = if (message.fromMe) {
        RoundedCornerShape(
            topStart = 20.dp,
            topEnd = topCorner,
            bottomStart = 20.dp,
            bottomEnd = tailCorner,
        )
    } else {
        RoundedCornerShape(
            topStart = topCorner,
            topEnd = 20.dp,
            bottomStart = tailCorner,
            bottomEnd = 20.dp,
        )
    }

    val bubbleBg = if (message.fromMe) palette.myBubble else palette.theirBubble
    val bubbleFg = if (message.fromMe) palette.myBubbleText else palette.text
    val subFg = if (message.fromMe) palette.myBubbleText.copy(alpha = 0.72f) else palette.muted

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(
                top = if (groupedWithPrev) 2.dp else 7.dp,
                bottom = if (groupedWithNext) 1.dp else 4.dp,
            )
            .pointerInput(message.id) {
                detectHorizontalDragGestures(
                    onDragEnd = {
                        if (abs(rawDragPx) >= thresholdPx) {
                            onSwipeReply()
                        }
                        rawDragPx = 0f
                    },
                    onDragCancel = { rawDragPx = 0f },
                    onHorizontalDrag = { _, dragAmount ->
                        rawDragPx = (rawDragPx + dragAmount * 0.65f).coerceIn(-maxDragPx, maxDragPx)
                    },
                )
            },
    ) {
        val replyProgress = (abs(animatedOffset) / thresholdPx).coerceIn(0f, 1f)
        if (replyProgress > 0.08f) {
            Box(
                modifier = Modifier
                    .align(if (message.fromMe) Alignment.CenterStart else Alignment.CenterEnd)
                    .padding(horizontal = 12.dp)
                    .size(34.dp)
                    .alpha(replyProgress)
                    .clip(CircleShape)
                    .background(palette.primarySoft),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    Icons.AutoMirrored.Rounded.Reply,
                    contentDescription = strings.actionReply,
                    tint = palette.primary,
                    modifier = Modifier.size(18.dp),
                )
            }
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .offset { IntOffset(animatedOffset.roundToInt(), 0) },
            horizontalAlignment = if (message.fromMe) Alignment.End else Alignment.Start,
        ) {
            Surface(
                shape = bubbleShape,
                color = bubbleBg,
                border = if (message.fromMe) null else BorderStroke(1.dp, palette.border),
                modifier = Modifier
                    .widthIn(min = 84.dp, max = 304.dp)
                    .clip(bubbleShape)
                    .combinedClickable(
                        onClick = {},
                        onLongClick = onLongPress,
                    ),
            ) {
                Column(modifier = Modifier.padding(horizontal = 13.dp, vertical = 9.dp)) {
                    message.replyTo?.let { quote ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(bottom = 7.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(
                                    if (message.fromMe) Color.Black.copy(alpha = 0.14f) else palette.elevated,
                                )
                                .padding(horizontal = 8.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Box(
                                modifier = Modifier
                                    .width(3.dp)
                                    .height(24.dp)
                                    .clip(RoundedCornerShape(99.dp))
                                    .background(if (message.fromMe) palette.myBubbleText else palette.primary),
                            )
                            Text(
                                text = quote.text,
                                style = MaterialTheme.typography.bodySmall,
                                color = bubbleFg.copy(alpha = 0.88f),
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }

                    Text(
                        text = message.text,
                        style = MaterialTheme.typography.bodyLarge,
                        color = bubbleFg,
                    )

                    Spacer(Modifier.height(4.dp))
                    Row(
                        modifier = Modifier.align(Alignment.End),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                    ) {
                        if (message.pinned) {
                            Icon(Icons.Rounded.PushPin, contentDescription = null, tint = subFg, modifier = Modifier.size(12.dp))
                        }
                        if (message.saved) {
                            Icon(Icons.Rounded.Bookmark, contentDescription = null, tint = subFg, modifier = Modifier.size(12.dp))
                        }
                        if (message.editedAtMs != null) {
                            Text(strings.editedLabel, fontSize = 10.sp, color = subFg)
                        }
                        Text(message.createdAtLabel, fontSize = 10.5.sp, color = subFg)
                        if (message.fromMe) {
                            SirajDeliveryStatusIcon(status = message.deliveryStatus, tint = subFg)
                        }
                    }
                }
            }

            if (message.reactions.isNotEmpty()) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    modifier = Modifier.padding(top = 3.dp, start = 4.dp, end = 4.dp),
                ) {
                    message.reactions.forEach { emoji ->
                        Surface(
                            onClick = { onReactionTap(emoji) },
                            shape = RoundedCornerShape(99.dp),
                            color = palette.surface,
                            border = BorderStroke(1.dp, palette.border),
                        ) {
                            Text(
                                text = emoji,
                                fontSize = 13.sp,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                            )
                        }
                    }
                }
            }
        }
    }
}

/**
 * Calm floating message composer supporting Reply preview, Edit mode, and real Send/Save controls.
 */
@Composable
fun SirajChatComposer(
    text: String,
    onTextChange: (String) -> Unit,
    replyPreview: String?,
    onClearReply: () -> Unit,
    editingPreview: String?,
    onCancelEdit: () -> Unit,
    onOpenTools: () -> Unit,
    onSend: () -> Unit,
) {
    val palette = LocalSirajPalette.current
    val strings = LocalSirajStrings.current
    val canSend = text.isNotBlank()
    val sendBg by animateColorAsState(
        targetValue = if (canSend) palette.primary else palette.elevated,
        label = "sendBtnBg",
    )
    val sendFg by animateColorAsState(
        targetValue = if (canSend) palette.primaryInk else palette.muted,
        label = "sendBtnFg",
    )

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(palette.surface)
            .navigationBarsPadding()
            .padding(horizontal = 12.dp, vertical = 8.dp),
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
                    border = BorderStroke(1.dp, palette.border),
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
                            tint = palette.primary,
                            modifier = Modifier.size(16.dp),
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = if (isEditing) strings.editingMessage else strings.replyingTo,
                                style = MaterialTheme.typography.labelSmall,
                                color = palette.primary,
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
                            modifier = Modifier.size(32.dp),
                        ) {
                            Icon(Icons.Rounded.Close, contentDescription = null, tint = palette.muted, modifier = Modifier.size(16.dp))
                        }
                    }
                }
            }
        }

        Row(
            verticalAlignment = Alignment.Bottom,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.fillMaxWidth(),
        ) {
            SirajIconTile(
                icon = Icons.Rounded.Tune,
                contentDescription = strings.chatToolsTitle,
                onClick = onOpenTools,
                tint = palette.muted,
            )

            OutlinedTextField(
                value = text,
                onValueChange = onTextChange,
                placeholder = { Text(strings.composerHint, color = palette.muted, style = MaterialTheme.typography.bodyMedium) },
                maxLines = 5,
                shape = RoundedCornerShape(22.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = palette.primary,
                    unfocusedBorderColor = palette.border,
                    focusedContainerColor = palette.background,
                    unfocusedContainerColor = palette.background,
                    focusedTextColor = palette.text,
                    unfocusedTextColor = palette.text,
                ),
                modifier = Modifier.weight(1f),
            )

            Surface(
                onClick = { if (canSend) onSend() },
                shape = CircleShape,
                color = sendBg,
                modifier = Modifier.size(48.dp),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = if (isEditing) Icons.Rounded.Check else Icons.AutoMirrored.Rounded.Send,
                        contentDescription = if (isEditing) strings.editingMessage else "Send",
                        tint = sendFg,
                        modifier = Modifier.size(21.dp),
                    )
                }
            }
        }
    }
}
