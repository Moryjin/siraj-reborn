package com.app.sirajmessenger.ui.screens

import android.Manifest
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.pm.PackageManager
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Forward
import androidx.compose.material.icons.automirrored.rounded.Reply
import androidx.compose.material.icons.rounded.Alarm
import androidx.compose.material.icons.rounded.Archive
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.BookmarkBorder
import androidx.compose.material.icons.rounded.BubbleChart
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.CloudUpload
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Forum
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Insights
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Menu
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.NotificationsOff
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.PersonAdd
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.Unarchive
import androidx.compose.material.icons.rounded.Verified
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.app.sirajmessenger.SirajViewModel
import com.app.sirajmessenger.data.model.CallType
import com.app.sirajmessenger.data.model.ChatMessage
import com.app.sirajmessenger.data.model.ChatThread
import com.app.sirajmessenger.data.model.MediaAttachment
import com.app.sirajmessenger.data.model.MediaAttachmentType
import com.app.sirajmessenger.data.model.ParsedRebornMessage
import com.app.sirajmessenger.data.model.RebornChatCustomization
import com.app.sirajmessenger.data.model.RebornMessageEffect
import com.app.sirajmessenger.data.model.RebornWireCodec
import com.app.sirajmessenger.data.model.ReplyReference
import com.app.sirajmessenger.data.model.SafetyNumberInfo
import com.app.sirajmessenger.data.model.normalizeSirajHandle
import com.app.sirajmessenger.ui.components.ActiveNowAndBubbleNotesRail
import com.app.sirajmessenger.ui.components.AvatarBadge
import com.app.sirajmessenger.ui.components.LanternEmptyCard
import com.app.sirajmessenger.ui.components.MessengerBubbleRow
import com.app.sirajmessenger.ui.components.RebornContactShareCard
import com.app.sirajmessenger.ui.components.RebornEffectBubbleContent
import com.app.sirajmessenger.ui.components.RebornLocationCard
import com.app.sirajmessenger.ui.components.RebornMessengerComposer
import com.app.sirajmessenger.ui.components.RebornPollCard
import com.app.sirajmessenger.ui.components.RebornStickerCard
import com.app.sirajmessenger.ui.components.RebornViewOnceCard
import com.app.sirajmessenger.ui.components.SeenPeerAvatarDot
import com.app.sirajmessenger.ui.components.SirajDateDivider
import com.app.sirajmessenger.ui.components.SirajPinnedBanner
import com.app.sirajmessenger.ui.components.SirajPrimaryButton
import com.app.sirajmessenger.ui.components.SirajQrShareCard
import com.app.sirajmessenger.ui.components.SirajSearchField
import com.app.sirajmessenger.ui.components.SirajSecondaryButton
import com.app.sirajmessenger.ui.components.SirajStatusBanner
import com.app.sirajmessenger.ui.components.accentColor
import com.app.sirajmessenger.ui.components.gradientBrush
import com.app.sirajmessenger.ui.theme.LocalSirajPalette
import com.app.sirajmessenger.ui.theme.LocalSirajStrings
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

private val QUICK_REACTIONS = listOf("❤️", "😂", "😮", "😢", "😡", "👍")

private fun isSameDay(aMs: Long, bMs: Long): Boolean {
    val ca = Calendar.getInstance().apply { timeInMillis = aMs }
    val cb = Calendar.getInstance().apply { timeInMillis = bMs }
    return ca.get(Calendar.YEAR) == cb.get(Calendar.YEAR) &&
        ca.get(Calendar.DAY_OF_YEAR) == cb.get(Calendar.DAY_OF_YEAR)
}

internal fun shouldGroupMessages(a: ChatMessage?, b: ChatMessage?): Boolean {
    if (a == null || b == null) return false
    if (a.fromMe != b.fromMe) return false
    if (!isSameDay(a.createdAtMs, b.createdAtMs)) return false
    return kotlin.math.abs(b.createdAtMs - a.createdAtMs) <= 3 * 60_000L
}

internal fun formatDateHeader(
    ms: Long,
    today: String,
    yesterday: String,
    nowMs: Long = System.currentTimeMillis(),
): String {
    if (isSameDay(ms, nowMs)) return today
    if (isSameDay(ms, nowMs - 86_400_000L)) return yesterday
    return SimpleDateFormat("d MMMM yyyy", Locale.getDefault()).format(Date(ms))
}

/**
 * 1:1 Authentic Facebook Messenger Chats Screen:
 * [☰ Drawer] [الدردشات] ... [👥] [✏️ New Message]
 * -> Soft Pill Search -> Active Now & 24h Bubble Notes Rail -> Compact Folder Chips -> Borderless Edge-to-Edge Chat Rows
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)
@Composable
fun ChatsScreen(
    vm: SirajViewModel,
    initialFilter: String = "all",
    onOpenDrawer: () -> Unit = {},
    onOpenChat: (String) -> Unit,
    onOpenAddFriend: () -> Unit,
    onOpenLan: () -> Unit,
    onOpenVault: () -> Unit,
    onOpenProfile: () -> Unit,
    onOpenAccount: () -> Unit,
    onOpenSearch: () -> Unit,
) {
    val palette = LocalSirajPalette.current
    val strings = LocalSirajStrings.current
    val state by vm.state.collectAsState()
    val cloudSignedIn by vm.cloudSignedIn.collectAsState()
    val pendingOutbox by vm.pendingOutboxCount.collectAsState()
    val chatCustomizations by vm.chatCustomizations.collectAsState()
    val bubbleNotes by vm.bubbleNotes.collectAsState()
    val reminders by vm.reminders.collectAsState()
    val scheduledMessages by vm.scheduledMessages.collectAsState()

    var query by remember { mutableStateOf("") }
    var filter by remember(initialFilter) { mutableStateOf(initialFilter) }
    var sheetChat by remember { mutableStateOf<ChatThread?>(null) }
    var showCreateGroup by remember { mutableStateOf(false) }
    var showBubbleNoteSheet by remember { mutableStateOf(false) }

    val myHandle = remember(state.profile.sirajId) { normalizeSirajHandle(state.profile.sirajId.ifBlank { "me" }) }
    val notesByHandle = remember(bubbleNotes) { bubbleNotes.associateBy { it.authorHandle } }
    val myBubbleNote = notesByHandle[myHandle]

    val blockedSet = remember(state.blockedHandles) { state.blockedHandles.map { it.lowercase() }.toSet() }
    val visibleChats = remember(state.chats, blockedSet, query, filter, chatCustomizations) {
        state.chats
            .filter { !it.hidden && it.handle.lowercase() !in blockedSet }
            .filter { chat ->
                val custom = chatCustomizations[chat.id]
                val archived = custom?.archivedChat == true
                when (filter) {
                    "archived" -> archived
                    "unread" -> !archived && chat.unreadCount > 0
                    "groups" -> !archived && chat.isGroup
                    "pinned" -> !archived && custom?.pinnedChat == true
                    else -> !archived
                }
            }
            .filter { chat ->
                val q = query.trim().lowercase()
                val nick = chatCustomizations[chat.id]?.nickname.orEmpty().lowercase()
                q.isEmpty() ||
                    chat.name.lowercase().contains(q) ||
                    nick.contains(q) ||
                    chat.handle.lowercase().contains(q) ||
                    chat.lastMessage.lowercase().contains(q)
            }
            .sortedByDescending { chat -> if (chatCustomizations[chat.id]?.pinnedChat == true) 1 else 0 }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(if (palette.isLiquidGlass) androidx.compose.ui.graphics.Color.Transparent else palette.background)
            .statusBarsPadding(),
    ) {
        LazyColumn(
            contentPadding = PaddingValues(top = 6.dp, bottom = 92.dp),
            modifier = Modifier.fillMaxSize(),
        ) {
            // 1. Pure Facebook Messenger Top Bar (☰ + Bold Title + Circular Group & Compose Pencil Buttons)
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        IconButton(
                            onClick = onOpenDrawer,
                            modifier = Modifier
                                .size(40.dp)
                                .clip(CircleShape)
                                .background(palette.elevated),
                        ) {
                            Icon(Icons.Rounded.Menu, contentDescription = "القائمة", tint = palette.text, modifier = Modifier.size(22.dp))
                        }
                        Column {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                                Text(
                                    text = strings.tabChats,
                                    style = MaterialTheme.typography.headlineMedium,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = palette.text,
                                )
                                Box(
                                    modifier = Modifier
                                        .size(9.dp)
                                        .clip(CircleShape)
                                        .background(if (cloudSignedIn) Color(0xFF22C55E) else palette.primary)
                                        .clickable { if (cloudSignedIn) vm.syncCloudInbox() else onOpenAccount() },
                                )
                            }
                        }
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        IconButton(
                            onClick = { showCreateGroup = true },
                            modifier = Modifier
                                .size(38.dp)
                                .clip(CircleShape)
                                .background(palette.elevated),
                        ) {
                            Icon(Icons.Rounded.Groups, contentDescription = "مجموعة جديدة", tint = palette.text, modifier = Modifier.size(20.dp))
                        }
                        IconButton(
                            onClick = onOpenAddFriend,
                            modifier = Modifier
                                .size(38.dp)
                                .clip(CircleShape)
                                .background(palette.elevated),
                        ) {
                            Icon(Icons.Rounded.Edit, contentDescription = "رسالة جديدة", tint = palette.text, modifier = Modifier.size(20.dp))
                        }
                    }
                }
            }

            // 2. Messenger Soft Pill Search Bar
            item {
                Box(modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp)) {
                    SirajSearchField(
                        query = query,
                        onQueryChange = { query = it },
                        placeholder = "بحث في الدردشات والرسائل...",
                    )
                }
            }

            // 3. Messenger Signature Active Now & 24h Floating Thought Bubble Notes Rail
            item(key = "__active_rail__") {
                ActiveNowAndBubbleNotesRail(
                    myName = state.profile.name.ifBlank { strings.appName },
                    myNote = myBubbleNote,
                    chats = state.chats.filter { !it.hidden && chatCustomizations[it.id]?.archivedChat != true },
                    notesByHandle = notesByHandle,
                    nicknameForChat = { id -> chatCustomizations[id]?.nickname.orEmpty() },
                    onEditMyNote = { showBubbleNoteSheet = true },
                    onOpenChat = { peer ->
                        vm.markChatRead(peer.id)
                        onOpenChat(peer.id)
                    },
                )
            }

            // Optional Offline Outbox Banner
            if (pendingOutbox > 0) {
                item {
                    Surface(
                        onClick = { vm.retryOfflineOutbox() },
                        shape = RoundedCornerShape(14.dp),
                        color = palette.primarySoft,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 4.dp),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Icon(Icons.Rounded.CloudUpload, contentDescription = null, tint = palette.primary, modifier = Modifier.size(18.dp))
                            Text(
                                text = "${strings.outboxPending(pendingOutbox)} · ${strings.retryOutbox}",
                                style = MaterialTheme.typography.labelMedium,
                                color = palette.primary,
                            )
                        }
                    }
                }
            }

            // Active Reminders / Scheduled Messages compact strip (when any exist!)
            if (reminders.isNotEmpty() || scheduledMessages.isNotEmpty()) {
                item {
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        items(reminders.take(4), key = { it.id }) { rem ->
                            Surface(
                                onClick = { onOpenChat(rem.chatId) },
                                shape = RoundedCornerShape(14.dp),
                                color = palette.primarySoft,
                                border = BorderStroke(1.dp, palette.primary.copy(alpha = 0.4f)),
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    Icon(Icons.Rounded.Alarm, contentDescription = null, tint = palette.primary, modifier = Modifier.size(15.dp))
                                    Text("${rem.chatName}: ${rem.previewText.take(26)}", style = MaterialTheme.typography.labelSmall, color = palette.text)
                                    Icon(
                                        Icons.Rounded.Close,
                                        contentDescription = "إغلاق",
                                        tint = palette.muted,
                                        modifier = Modifier
                                            .size(14.dp)
                                            .clickable { vm.dismissReminder(rem.id) },
                                    )
                                }
                            }
                        }
                        if (scheduledMessages.isNotEmpty()) {
                            item {
                                Surface(
                                    shape = RoundedCornerShape(14.dp),
                                    color = palette.elevated,
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                                    ) {
                                        Icon(Icons.Rounded.Schedule, contentDescription = null, tint = Color(0xFFF59E0B), modifier = Modifier.size(15.dp))
                                        Text("${scheduledMessages.size} رسالة مجدولة", style = MaterialTheme.typography.labelSmall, color = palette.text)
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // 4. Compact Messenger Chat Folders Strip
            item {
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    val folders = listOf(
                        "all" to "الكل",
                        "unread" to "غير مقروءة",
                        "groups" to "المجموعات",
                        "pinned" to "المثبّتة",
                        "archived" to "الأرشيف",
                    )
                    items(folders) { (id, lbl) ->
                        val active = filter == id
                        Surface(
                            onClick = { filter = id },
                            shape = RoundedCornerShape(999.dp),
                            color = if (active) palette.primarySoft else palette.elevated,
                        ) {
                            Text(
                                text = lbl,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                                color = if (active) palette.primary else palette.muted,
                                modifier = Modifier.padding(horizontal = 13.dp, vertical = 6.dp),
                            )
                        }
                    }
                }
            }

            // 5. Flat Edge-to-Edge Borderless Messenger Chat List Rows
            if (visibleChats.isEmpty()) {
                item {
                    Box(modifier = Modifier.padding(16.dp)) {
                        LanternEmptyCard(
                            icon = Icons.Rounded.Forum,
                            title = if (filter == "archived") "لا توجد دردشات مؤرشفة" else strings.noChatsTitle,
                            description = if (filter == "archived") "اضغط مطوّلاً على أي محادثة لأرشفتها وإبقاء قائمتك نظيفة." else strings.noChatsDesc,
                            actions = {
                                SirajPrimaryButton(
                                    text = strings.startChatCta,
                                    icon = Icons.Rounded.PersonAdd,
                                    onClick = onOpenAddFriend,
                                )
                                SirajSecondaryButton(
                                    text = strings.openNotesCta,
                                    icon = Icons.Rounded.Bookmark,
                                    onClick = {
                                        val notesId = vm.openSelfNotes()
                                        onOpenChat(notesId)
                                    },
                                )
                            },
                        )
                    }
                }
            } else {
                items(visibleChats, key = { it.id }) { chat ->
                    val custom = chatCustomizations[chat.id]
                    val displayName = custom?.nickname?.takeIf { it.isNotBlank() } ?: chat.name
                    val isUnread = chat.unreadCount > 0
                    val prettyLastMsg = RebornWireCodec.formatPreview(chat.lastMessage)
                    val lastMsgFromMe = chat.messages.lastOrNull()?.fromMe == true

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .combinedClickable(
                                onClick = {
                                    vm.markChatRead(chat.id)
                                    onOpenChat(chat.id)
                                },
                                onLongClick = { sheetChat = chat },
                            )
                            .padding(horizontal = 16.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(13.dp),
                    ) {
                        // 56dp Messenger Avatar + Optional Vanish Violet Ring + Green Active Dot
                        Box(modifier = Modifier.size(56.dp)) {
                            Box(
                                modifier = Modifier
                                    .size(56.dp)
                                    .clip(CircleShape)
                                    .then(
                                        if (custom?.vanishModeEnabled == true) {
                                            Modifier.border(2.dp, Color(0xFFA855F7), CircleShape).padding(2.dp)
                                        } else Modifier,
                                    ),
                                contentAlignment = Alignment.Center,
                            ) {
                                AvatarBadge(name = displayName, colorHex = chat.avatarColorHex, size = 54.dp)
                            }
                            if (chat.isCloud) {
                                Box(
                                    modifier = Modifier
                                        .align(Alignment.BottomEnd)
                                        .size(15.dp)
                                        .clip(CircleShape)
                                        .background(Color(0xFF22C55E))
                                        .border(2.5.dp, palette.background, CircleShape),
                                )
                            }
                        }

                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp),
                            ) {
                                Text(
                                    text = displayName,
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = if (isUnread) FontWeight.ExtraBold else FontWeight.SemiBold,
                                    color = palette.text,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f, fill = false),
                                )
                                if (chat.verified) {
                                    Icon(Icons.Rounded.Verified, contentDescription = null, tint = palette.primary, modifier = Modifier.size(15.dp))
                                }
                                if (custom?.pinnedChat == true) {
                                    Icon(Icons.Rounded.PushPin, contentDescription = null, tint = palette.primary, modifier = Modifier.size(13.dp))
                                }
                                if (custom?.vanishModeEnabled == true) {
                                    Icon(Icons.Rounded.VisibilityOff, contentDescription = null, tint = Color(0xFFA855F7), modifier = Modifier.size(13.dp))
                                }
                                if (chat.muted) {
                                    Icon(Icons.Rounded.NotificationsOff, contentDescription = null, tint = palette.muted, modifier = Modifier.size(13.dp))
                                }
                            }
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                val preview = if (chat.draftText.isNotBlank()) {
                                    "${strings.draftPrefix}${chat.draftText}"
                                } else {
                                    (if (lastMsgFromMe) "أنت: " else "") + prettyLastMsg.ifBlank { chat.handle }
                                }
                                Text(
                                    text = preview,
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = if (isUnread) FontWeight.Bold else FontWeight.Normal,
                                    color = if (chat.draftText.isNotBlank()) palette.primary else if (isUnread) palette.text else palette.muted,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f, fill = false),
                                )
                                Text(
                                    text = "· ${chat.updatedAtLabel}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = palette.muted,
                                )
                            }
                        }

                        // Trailing Messenger Signature Status: Blue Unread Dot OR Mini Seen Peer Avatar!
                        if (isUnread) {
                            Box(
                                modifier = Modifier
                                    .size(12.dp)
                                    .clip(CircleShape)
                                    .background(palette.primary),
                            )
                        } else if (lastMsgFromMe) {
                            SeenPeerAvatarDot(peerName = displayName, avatarColorHex = chat.avatarColorHex)
                        }
                    }
                }
            }
        }
    }

    // Long-press Messenger Chat Row Action Sheet (Pin, Archive, Bubble, Mute, Vault, Delete)
    sheetChat?.let { target ->
        val cCustom = chatCustomizations[target.id]
        ModalBottomSheet(
            onDismissRequest = { sheetChat = null },
            containerColor = palette.surface,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 18.dp)
                    .padding(bottom = 26.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Text(cCustom?.nickname?.takeIf { it.isNotBlank() } ?: target.name, style = MaterialTheme.typography.titleLarge, color = palette.text)
                Spacer(Modifier.height(6.dp))
                SheetActionRow(
                    icon = Icons.Rounded.PushPin,
                    title = if (cCustom?.pinnedChat == true) "إلغاء تثبيت المحادثة" else "تثبيت المحادثة بالأعلى",
                    tint = palette.primary,
                ) {
                    vm.toggleChatPinned(target.id)
                    sheetChat = null
                }
                SheetActionRow(
                    icon = if (cCustom?.archivedChat == true) Icons.Rounded.Unarchive else Icons.Rounded.Archive,
                    title = if (cCustom?.archivedChat == true) "إخراج من الأرشيف" else "أرشفة المحادثة",
                ) {
                    vm.toggleChatArchived(target.id)
                    sheetChat = null
                }
                SheetActionRow(
                    icon = Icons.Rounded.BubbleChart,
                    title = "فتح كفقاعة دردشة عائمة (Bubble)",
                    tint = palette.primary,
                ) {
                    vm.openChatBubble(target)
                    sheetChat = null
                }
                SheetActionRow(
                    icon = if (target.muted) Icons.Rounded.NotificationsActive else Icons.Rounded.NotificationsOff,
                    title = if (target.muted) strings.unmuteChat else strings.muteChat,
                ) {
                    vm.setChatMuted(target.id, !target.muted)
                    sheetChat = null
                }
                SheetActionRow(
                    icon = Icons.Rounded.Lock,
                    title = if (target.hidden) strings.removeFromVault else strings.moveToVault,
                ) {
                    vm.setChatHidden(target.id, !target.hidden)
                    sheetChat = null
                }
                SheetActionRow(
                    icon = Icons.Rounded.Delete,
                    title = strings.deleteChat,
                    tint = palette.danger,
                ) {
                    vm.deleteChat(target.id)
                    sheetChat = null
                }
            }
        }
    }

    if (showCreateGroup) {
        CreateOrJoinGroupSheet(
            vm = vm,
            onDismiss = { showCreateGroup = false },
            onGroupReady = { id -> onOpenChat(id) },
        )
    }

    if (showBubbleNoteSheet) {
        RebornBubbleNoteComposerSheet(
            existingNote = myBubbleNote,
            onDismiss = { showBubbleNoteSheet = false },
            onSave = { txt, mood -> vm.postBubbleNote(txt, mood) },
            onClear = { vm.clearMyBubbleNote() },
        )
    }
}

@Composable
private fun SheetActionRow(
    icon: ImageVector,
    title: String,
    tint: Color? = null,
    onClick: () -> Unit,
) {
    val palette = LocalSirajPalette.current
    val color = tint ?: palette.text
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Icon(icon, contentDescription = null, tint = color, modifier = Modifier.size(20.dp))
        Text(title, style = MaterialTheme.typography.titleMedium, color = color)
    }
}

/**
 * 1:1 Authentic Facebook Messenger Chat Detail Screen:
 * - Minimalist Messenger Header: Back + 38dp Avatar/Green Dot + Nickname + "نشط الآن" + ONLY 📞 📹 ⓘ (tinted in Chat Theme!)
 * - Every outgoing bubble painted in live Chat Gradient (`MessengerBubbleRow`) with 28dp peer avatar on group tail & 16dp Seen Peer Dot
 * - Single-row Messenger Bottom Composer (`+`, Image, Mic, Pill Input + Stickers/Quick Replies, Quick Reaction 👍 / Send)
 * - Full Messenger Chat Info Sheet (`ⓘ`) hosting ALL 10 Power Features + Themes + Vanish Mode + Media/Links/Insights + AI Catch-Up!
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)
@Composable
fun ChatDetailScreen(
    vm: SirajViewModel,
    chatId: String,
    onBack: () -> Unit,
    onStartCall: () -> Unit = {},
) {
    val palette = LocalSirajPalette.current
    val strings = LocalSirajStrings.current
    val context = LocalContext.current
    val state by vm.state.collectAsState()
    val peerTypingChatId by vm.peerTypingChatId.collectAsState()
    val voiceRecording by vm.voiceRecordingState.collectAsState()
    val voicePlayback by vm.voicePlaybackState.collectAsState()
    val chatCustomizations by vm.chatCustomizations.collectAsState()
    val scheduledMessages by vm.scheduledMessages.collectAsState()
    val quickReplies by vm.quickReplies.collectAsState()
    val consumedViewOnceIds by vm.consumedViewOnceIds.collectAsState()

    val isPeerTyping = peerTypingChatId == chatId
    val chat = state.chats.find { it.id == chatId }
    val custom = chatCustomizations[chatId] ?: RebornChatCustomization(chatId = chatId)
    val chatTheme = custom.theme
    val vanishMode = custom.vanishModeEnabled
    val peerDisplayName = custom.nickname.takeIf { it.isNotBlank() } ?: (chat?.name ?: strings.tabChats)

    var draft by remember(chatId) { mutableStateOf(chat?.draftText.orEmpty()) }
    var selectedEffect by remember(chatId) { mutableStateOf(RebornMessageEffect.NONE) }
    var replyTarget by remember { mutableStateOf<ReplyReference?>(null) }
    var editTarget by remember { mutableStateOf<ChatMessage?>(null) }
    var selectedMsg by remember { mutableStateOf<ChatMessage?>(null) }
    var reminderTargetMsg by remember { mutableStateOf<ChatMessage?>(null) }
    var forwardMsg by remember { mutableStateOf<ChatMessage?>(null) }
    var viewerImage by remember { mutableStateOf<MediaAttachment?>(null) }

    var showChatInfoSheet by remember { mutableStateOf(false) }
    var showCustomizationSheet by remember { mutableStateOf(false) }
    var showPollSheet by remember { mutableStateOf(false) }
    var showStickersSheet by remember { mutableStateOf(false) }
    var showPlusPowerSheet by remember { mutableStateOf(false) }
    var showMediaInsightsSheet by remember { mutableStateOf(false) }
    var showCatchUpSheet by remember { mutableStateOf(false) }
    var showGroupMgmt by remember { mutableStateOf(false) }
    var showSafetySheet by remember { mutableStateOf(false) }
    var safetyLoading by remember { mutableStateOf(false) }
    var safetyInfo by remember { mutableStateOf<SafetyNumberInfo?>(null) }
    var showInChatSearch by remember { mutableStateOf(false) }
    var searchQuery by remember { mutableStateOf("") }
    var pinnedCycleIndex by remember { mutableIntStateOf(0) }
    val coroutineScope = rememberCoroutineScope()

    val imagePicker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) vm.sendUriAttachment(chatId, uri, MediaAttachmentType.IMAGE)
    }
    val micPermissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) vm.mediaEngine.startVoiceRecording()
    }
    var pendingCallType by remember { mutableStateOf<CallType?>(null) }
    val callPermLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { results ->
        val audioOk = results[Manifest.permission.RECORD_AUDIO] == true
        val ct = pendingCallType
        pendingCallType = null
        if (audioOk && ct != null) {
            vm.startCall(chatId, ct)
            onStartCall()
        }
    }

    val listState = rememberLazyListState()

    DisposableEffect(chatId) {
        vm.openChatSession(chatId)
        onDispose {
            vm.saveDraft(chatId, draft)
            vm.closeChatSession()
        }
    }

    val allMessages = chat?.messages.orEmpty()
    val streakDays = remember(allMessages) {
        com.app.sirajmessenger.data.model.RebornAnalyticsEngine.computeChatStreakDays(allMessages)
    }
    val pinnedMessages = remember(allMessages) { allMessages.filter { it.pinned } }
    val displayedMessages = remember(allMessages, showInChatSearch, searchQuery) {
        val visibleBase = allMessages.filterNot { RebornWireCodec.parse(it.text) is ParsedRebornMessage.PollVote }
        val q = searchQuery.trim().lowercase()
        if (!showInChatSearch || q.isEmpty()) visibleBase
        else visibleBase.filter { it.text.lowercase().contains(q) }
    }
    val lastOutgoingSeenId = remember(displayedMessages) {
        displayedMessages.lastOrNull { it.fromMe }?.id
    }

    LaunchedEffect(displayedMessages.size) {
        if (displayedMessages.isNotEmpty() && !showInChatSearch) {
            listState.animateScrollToItem(displayedMessages.lastIndex)
        }
    }

    val screenBg = if (vanishMode) Color(0xFF06040D) else palette.background
    val headerBg = if (vanishMode) Color(0xFF100A1F) else palette.surface
    val accentTint = if (vanishMode) Color(0xFFA855F7) else chatTheme.accentColor()

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(screenBg),
    ) {
        com.app.sirajmessenger.ui.components.RebornAnimatedMeshBackdrop(
            theme = chatTheme,
            vanishMode = vanishMode,
            modifier = Modifier.matchParentSize(),
        )
    Column(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .imePadding(),
    ) {
        // 1. Pure Facebook Messenger Top Header (Back + 38dp Avatar/Green Dot + Name + "نشط الآن" + ONLY 📞 📹 ⓘ)
        Surface(
            color = headerBg,
            shadowElevation = 1.dp,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                IconButton(onClick = onBack, modifier = Modifier.size(38.dp)) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = strings.back, tint = accentTint)
                }

                Row(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(12.dp))
                        .clickable { showChatInfoSheet = true }
                        .padding(vertical = 2.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Box(modifier = Modifier.size(38.dp)) {
                        AvatarBadge(
                            name = peerDisplayName,
                            colorHex = chat?.avatarColorHex ?: 0xFF0084FFL,
                            size = 38.dp,
                        )
                        Box(
                            modifier = Modifier
                                .align(Alignment.BottomEnd)
                                .size(11.dp)
                                .clip(CircleShape)
                                .background(Color(0xFF22C55E))
                                .border(2.dp, headerBg, CircleShape),
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(
                                text = peerDisplayName,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = if (vanishMode) Color.White else palette.text,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            if (chat?.verified == true) {
                                Icon(Icons.Rounded.Verified, contentDescription = null, tint = accentTint, modifier = Modifier.size(14.dp))
                            }
                            if (streakDays >= 2) {
                                Surface(
                                    shape = RoundedCornerShape(999.dp),
                                    color = Color(0xFFF97316).copy(alpha = 0.16f),
                                ) {
                                    Text(
                                        text = "🔥 $streakDays",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = Color(0xFFF97316),
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp),
                                    )
                                }
                            }
                        }
                        Text(
                            text = when {
                                isPeerTyping -> "يكتب الآن..."
                                vanishMode -> "إخفاء محلي قديم (غير محذوف) ⚠️"
                                else -> "نشط الآن"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = when {
                                vanishMode -> Color(0xFFC084FC)
                                isPeerTyping -> accentTint
                                else -> Color(0xFF22C55E)
                            },
                            maxLines = 1,
                        )
                    }
                }

                // ONLY the 3 iconic Messenger header actions: Call, Video, Info ⓘ!
                IconButton(
                    onClick = {
                        val hasAudio = ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
                        if (hasAudio) {
                            vm.startCall(chatId, CallType.AUDIO)
                            onStartCall()
                        } else {
                            pendingCallType = CallType.AUDIO
                            callPermLauncher.launch(arrayOf(Manifest.permission.RECORD_AUDIO))
                        }
                    },
                    modifier = Modifier.size(38.dp),
                ) {
                    Icon(Icons.Rounded.Call, contentDescription = "مكالمة صوتية", tint = accentTint, modifier = Modifier.size(22.dp))
                }
                IconButton(
                    onClick = {
                        val hasAudio = ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
                        val hasCam = ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED
                        if (hasAudio && hasCam) {
                            vm.startCall(chatId, CallType.VIDEO)
                            onStartCall()
                        } else {
                            pendingCallType = CallType.VIDEO
                            callPermLauncher.launch(arrayOf(Manifest.permission.RECORD_AUDIO, Manifest.permission.CAMERA))
                        }
                    },
                    modifier = Modifier.size(38.dp),
                ) {
                    Icon(Icons.Rounded.Videocam, contentDescription = "مكالمة فيديو", tint = accentTint, modifier = Modifier.size(24.dp))
                }
                IconButton(
                    onClick = { showChatInfoSheet = true },
                    modifier = Modifier.size(38.dp),
                ) {
                    Icon(Icons.Rounded.Info, contentDescription = "معلومات المحادثة", tint = accentTint, modifier = Modifier.size(22.dp))
                }
            }
        }

        // Expandable In-Chat Search Bar
        AnimatedVisibility(
            visible = showInChatSearch,
            enter = fadeIn() + expandVertically(),
            exit = fadeOut() + shrinkVertically(),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(headerBg)
                    .padding(horizontal = 12.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Box(modifier = Modifier.weight(1f)) {
                    SirajSearchField(
                        query = searchQuery,
                        onQueryChange = { searchQuery = it },
                        placeholder = strings.searchInChatPlaceholder,
                    )
                }
                IconButton(onClick = { showInChatSearch = false; searchQuery = "" }) {
                    Icon(Icons.Rounded.Close, contentDescription = "إغلاق", tint = palette.muted)
                }
            }
        }

        // Vanish Mode Pitch-Black Banner
        AnimatedVisibility(
            visible = vanishMode,
            enter = fadeIn() + expandVertically(),
            exit = fadeOut() + shrinkVertically(),
        ) {
            Surface(
                color = Color(0xFF1B1033),
                border = BorderStroke(1.dp, Color(0xFF7C3AED).copy(alpha = 0.65f)),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 7.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        text = "⚠️ تنبيه: الإخفاء المحلي القديم مفعّل — لا يحذف الرسائل من الخادم أو الطرف الآخر. أغلقه الآن.",
                        style = MaterialTheme.typography.labelSmall,
                        color = Color(0xFFFDE68A),
                        modifier = Modifier.weight(1f),
                    )
                    TextButton(onClick = { vm.toggleVanishMode(chatId) }) {
                        Text("إيقاف", color = Color(0xFFC084FC), fontWeight = FontWeight.Bold)
                    }
                }
            }
        }

        val groupAnn = chat?.groupInfo?.pinnedAnnouncement.orEmpty()
        if (chat?.isGroup == true && groupAnn.isNotBlank()) {
            SirajStatusBanner(message = "📢 إعلان المجموعة: $groupAnn")
        }

        if (pinnedMessages.isNotEmpty()) {
            val activePinned = pinnedMessages[pinnedCycleIndex % pinnedMessages.size]
            SirajPinnedBanner(
                messageText = RebornWireCodec.formatPreview(activePinned.text),
                pinnedCount = pinnedMessages.size,
                onClick = { pinnedCycleIndex = (pinnedCycleIndex + 1) % pinnedMessages.size },
            )
        }

        // 2. Authentic Messenger Message Stream
        if (displayedMessages.isEmpty()) {
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(24.dp),
                contentAlignment = Alignment.Center,
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    AvatarBadge(name = peerDisplayName, colorHex = chat?.avatarColorHex ?: 0xFF0084FFL, size = 84.dp)
                    Text(peerDisplayName, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold, color = if (vanishMode) Color.White else palette.text)
                    Text(chat?.handle.orEmpty(), style = MaterialTheme.typography.bodySmall, color = palette.muted)
                    Text(
                        "ابدأ المحادثة على شبكة سراج أو أرسل تحية سريعة 👋",
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.muted,
                        textAlign = TextAlign.Center,
                    )
                }
            }
        } else {
            LazyColumn(
                state = listState,
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
            ) {
                itemsIndexed(displayedMessages, key = { _, msg -> msg.id }) { idx, msg ->
                    val prev = displayedMessages.getOrNull(idx - 1)
                    val next = displayedMessages.getOrNull(idx + 1)
                    val showDate = prev == null || !isSameDay(prev.createdAtMs, msg.createdAtMs)
                    if (showDate) {
                        SirajDateDivider(
                            label = formatDateHeader(msg.createdAtMs, strings.today, strings.yesterday),
                        )
                    }

                    val msgAttachment = msg.attachment
                    if (msgAttachment != null) {
                        MessageAttachmentCard(
                            messageId = msg.id,
                            attachment = msgAttachment,
                            fromMe = msg.fromMe,
                            playbackState = voicePlayback,
                            onToggleVoice = { id, src -> vm.mediaEngine.toggleVoicePlayback(id, src) },
                            onOpenImage = { viewerImage = it },
                            onCycleVoiceSpeed = { vm.cycleVoicePlaybackSpeed() },
                        )
                    }

                    when (val parsed = RebornWireCodec.parse(msg.text)) {
                        is ParsedRebornMessage.GiantReaction -> {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                                horizontalArrangement = if (msg.fromMe) Arrangement.End else Arrangement.Start,
                            ) {
                                Text(
                                    text = parsed.emoji,
                                    fontSize = 52.sp,
                                    modifier = Modifier.combinedClickable(
                                        onClick = {},
                                        onLongClick = { selectedMsg = msg },
                                        onDoubleClick = { vm.toggleReaction(chatId, msg.id, custom.quickReactionEmoji) },
                                    ),
                                )
                            }
                        }

                        is ParsedRebornMessage.Poll -> {
                            val tally = RebornWireCodec.computePollTally(allMessages, parsed.poll)
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp),
                                horizontalArrangement = if (msg.fromMe) Arrangement.End else Arrangement.Start,
                            ) {
                                RebornPollCard(
                                    tally = tally,
                                    theme = chatTheme,
                                    onVote = { optIdx, optLabel -> vm.voteInPoll(chatId, parsed.poll.pollId, optIdx, optLabel) },
                                )
                            }
                        }

                        is ParsedRebornMessage.ViewOnce -> {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                                horizontalArrangement = if (msg.fromMe) Arrangement.End else Arrangement.Start,
                            ) {
                                RebornViewOnceCard(
                                    messageId = msg.id,
                                    secretText = parsed.secretText,
                                    fromMe = msg.fromMe,
                                    consumed = msg.id in consumedViewOnceIds,
                                    theme = chatTheme,
                                    onConsume = { vm.markViewOnceConsumed(it) },
                                )
                            }
                        }

                        is ParsedRebornMessage.Sticker -> {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                                horizontalArrangement = if (msg.fromMe) Arrangement.End else Arrangement.Start,
                            ) {
                                RebornStickerCard(
                                    glyph = parsed.glyph,
                                    title = parsed.title,
                                    theme = chatTheme,
                                )
                            }
                        }

                        is ParsedRebornMessage.LocationPin -> {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(vertical = 5.dp),
                                horizontalArrangement = if (msg.fromMe) Arrangement.End else Arrangement.Start,
                            ) {
                                RebornLocationCard(
                                    label = parsed.label,
                                    lat = parsed.lat,
                                    lng = parsed.lng,
                                    theme = chatTheme,
                                )
                            }
                        }

                        is ParsedRebornMessage.ContactCard -> {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(vertical = 5.dp),
                                horizontalArrangement = if (msg.fromMe) Arrangement.End else Arrangement.Start,
                            ) {
                                RebornContactShareCard(
                                    displayName = parsed.displayName,
                                    handle = parsed.handle,
                                    theme = chatTheme,
                                    onStartDirectChat = { handle ->
                                        coroutineScope.launch {
                                            vm.addFriendOrStartCloudChat(handle)
                                            Toast.makeText(context, "تمت إضافة $handle للمحادثات", Toast.LENGTH_SHORT).show()
                                        }
                                    },
                                )
                            }
                        }

                        is ParsedRebornMessage.Effect -> {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(vertical = 3.dp),
                                horizontalArrangement = if (msg.fromMe) Arrangement.End else Arrangement.Start,
                            ) {
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(20.dp))
                                        .background(
                                            if (msg.fromMe) chatTheme.gradientBrush()
                                            else SolidColor(if (vanishMode) Color(0xFF1A1230) else palette.theirBubble),
                                        )
                                        .combinedClickable(
                                            onClick = {},
                                            onLongClick = { selectedMsg = msg },
                                            onDoubleClick = { vm.toggleReaction(chatId, msg.id, custom.quickReactionEmoji) },
                                        )
                                        .padding(horizontal = 14.dp, vertical = 10.dp),
                                ) {
                                    RebornEffectBubbleContent(
                                        effect = parsed.effect,
                                        text = parsed.text,
                                        fromMe = msg.fromMe,
                                        theme = chatTheme,
                                        isVanish = parsed.isVanish,
                                    )
                                }
                            }
                        }

                        is ParsedRebornMessage.Vanish -> {
                            MessengerBubbleRow(
                                message = msg.copy(text = "👻 ${parsed.text}"),
                                chatTheme = chatTheme,
                                peerName = peerDisplayName,
                                peerAvatarColorHex = chat?.avatarColorHex ?: 0xFF7C3AEDL,
                                vanishMode = true,
                                groupedWithPrev = shouldGroupMessages(prev, msg),
                                groupedWithNext = shouldGroupMessages(msg, next),
                                onDoubleTapReact = { vm.toggleReaction(chatId, msg.id, custom.quickReactionEmoji) },
                                onLongPress = { selectedMsg = msg },
                                onSwipeReply = {
                                    editTarget = null
                                    replyTarget = ReplyReference(id = msg.id, text = parsed.text, fromMe = msg.fromMe)
                                },
                                onReactionTap = { emoji -> vm.toggleReaction(chatId, msg.id, emoji) },
                            )
                        }

                        else -> {
                            MessengerBubbleRow(
                                message = msg,
                                chatTheme = chatTheme,
                                peerName = peerDisplayName,
                                peerAvatarColorHex = chat?.avatarColorHex ?: 0xFF0084FFL,
                                vanishMode = vanishMode,
                                groupedWithPrev = shouldGroupMessages(prev, msg),
                                groupedWithNext = shouldGroupMessages(msg, next),
                                onDoubleTapReact = { vm.toggleReaction(chatId, msg.id, custom.quickReactionEmoji) },
                                onLongPress = { selectedMsg = msg },
                                onSwipeReply = {
                                    editTarget = null
                                    replyTarget = ReplyReference(id = msg.id, text = msg.text, fromMe = msg.fromMe)
                                },
                                onReactionTap = { emoji -> vm.toggleReaction(chatId, msg.id, emoji) },
                            )
                        }
                    }

                    // Messenger Signature 16dp Seen Peer Avatar Dot tucked beneath the last outgoing message
                    if (msg.id == lastOutgoingSeenId && chat != null) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 2.dp, bottom = 4.dp, end = 2.dp),
                            horizontalArrangement = Arrangement.End,
                        ) {
                            SeenPeerAvatarDot(peerName = peerDisplayName, avatarColorHex = chat.avatarColorHex)
                        }
                    }
                }
            }
        }

        // 3. Single-Row Authentic Messenger Bottom Bar (or Live Voice Recorder)
        if (voiceRecording.isRecording) {
            VoiceRecordingLiveBar(
                recording = voiceRecording,
                onCancel = { vm.mediaEngine.cancelVoiceRecording() },
                onSendVoice = {
                    val voice = vm.mediaEngine.stopAndFinishVoiceRecording()
                    if (voice != null) vm.sendPreparedAttachment(chatId, voice)
                },
            )
        } else {
            RebornMessengerComposer(
                text = draft,
                onTextChange = {
                    draft = it
                    if (editTarget == null) {
                        vm.saveDraft(chatId, it)
                        vm.notifyTyping(chatId, it.isNotBlank())
                    }
                },
                chatTheme = chatTheme,
                quickReactionEmoji = custom.quickReactionEmoji,
                vanishMode = vanishMode,
                selectedEffect = selectedEffect,
                onSelectEffect = { selectedEffect = it },
                replyPreview = replyTarget?.text,
                onClearReply = { replyTarget = null },
                editingPreview = editTarget?.text,
                onCancelEdit = {
                    editTarget = null
                    draft = chat?.draftText.orEmpty()
                },
                onOpenPlusMenu = { showPlusPowerSheet = true },
                onPickImage = { imagePicker.launch("image/*") },
                onStartVoice = {
                    val hasMic = ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
                    if (hasMic) vm.mediaEngine.startVoiceRecording()
                    else micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                },
                onOpenStickersAndReplies = { showStickersSheet = true },
                onOpenPollSheet = { showPollSheet = true },
                onSend = {
                    val editing = editTarget
                    if (editing != null) {
                        vm.editMessage(chatId, editing.id, draft)
                        editTarget = null
                        draft = ""
                    } else {
                        if (selectedEffect != RebornMessageEffect.NONE || vanishMode) {
                            vm.sendEffectMessage(chatId, draft, selectedEffect, replyTarget)
                        } else {
                            vm.sendMessage(chatId, draft, replyTarget)
                        }
                        selectedEffect = RebornMessageEffect.NONE
                        replyTarget = null
                        draft = ""
                        vm.saveDraft(chatId, "")
                    }
                },
                onQuickReactionTap = { vm.sendMessage(chatId, custom.quickReactionEmoji) },
                onQuickReactionLongPress = { vm.sendGiantQuickReaction(chatId) },
            )
        }
    }
    }

    // Message Long-Press Sheet (Messenger Emoji Bar + Reply + Remind Me ⏰ + Edit + Forward + Copy + Pin + Save + Delete)
    selectedMsg?.let { msg ->
        ModalBottomSheet(onDismissRequest = { selectedMsg = null }, containerColor = palette.surface) {
            Column(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 18.dp).padding(bottom = 26.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(bottom = 10.dp),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                ) {
                    QUICK_REACTIONS.forEach { emoji ->
                        Surface(
                            onClick = { vm.toggleReaction(chatId, msg.id, emoji); selectedMsg = null },
                            shape = CircleShape,
                            color = palette.elevated,
                            modifier = Modifier.size(44.dp),
                        ) {
                            Box(contentAlignment = Alignment.Center) { Text(emoji, fontSize = 21.sp) }
                        }
                    }
                }
                HorizontalDivider(color = palette.border)
                SheetActionRow(Icons.AutoMirrored.Rounded.Reply, strings.actionReply) {
                    editTarget = null
                    replyTarget = ReplyReference(id = msg.id, text = RebornWireCodec.formatPreview(msg.text), fromMe = msg.fromMe)
                    selectedMsg = null
                }
                SheetActionRow(Icons.Rounded.Alarm, "ذكّرني بهذه الرسالة لاحقاً ⏰", tint = accentTint) {
                    reminderTargetMsg = msg
                    selectedMsg = null
                }
                if (msg.fromMe) {
                    SheetActionRow(Icons.Rounded.Edit, strings.actionEdit) {
                        replyTarget = null
                        editTarget = msg
                        draft = msg.text
                        selectedMsg = null
                    }
                }
                SheetActionRow(Icons.AutoMirrored.Rounded.Forward, strings.actionForward) {
                    forwardMsg = msg
                    selectedMsg = null
                }
                SheetActionRow(Icons.Rounded.ContentCopy, strings.actionCopy) {
                    val clip = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                    clip.setPrimaryClip(ClipData.newPlainText("Siraj Reborn", RebornWireCodec.formatPreview(msg.text)))
                    selectedMsg = null
                }
                SheetActionRow(Icons.Rounded.PushPin, if (msg.pinned) strings.actionUnpin else strings.actionPin) {
                    vm.toggleMessagePinned(chatId, msg.id)
                    selectedMsg = null
                }
                SheetActionRow(
                    if (msg.saved) Icons.Rounded.Bookmark else Icons.Rounded.BookmarkBorder,
                    if (msg.saved) strings.actionUnsave else strings.actionSave,
                ) {
                    vm.toggleMessageSaved(chatId, msg.id)
                    selectedMsg = null
                }
                SheetActionRow(Icons.Rounded.Delete, strings.actionDelete, tint = palette.danger) {
                    vm.deleteMessage(chatId, msg.id)
                    selectedMsg = null
                }
            }
        }
    }

    // Authentic Facebook Messenger Chat Info Hub Sheet (opened via ⓘ or Header tap!)
    if (showChatInfoSheet && chat != null) {
        ModalBottomSheet(onDismissRequest = { showChatInfoSheet = false }, containerColor = palette.surface) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 18.dp)
                    .padding(bottom = 28.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                AvatarBadge(name = peerDisplayName, colorHex = chat.avatarColorHex, size = 76.dp)
                Text(peerDisplayName, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold, color = palette.text)
                Text(chat.handle, style = MaterialTheme.typography.bodySmall, color = palette.muted)

                // 4 Circular Messenger Quick Actions Row (Theme, AI Catch-Up, Media/Insights, Search)
                Row(
                    modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                ) {
                    MessengerCircleAction(Icons.Rounded.Palette, "الثيم", accentTint) {
                        showChatInfoSheet = false
                        showCustomizationSheet = true
                    }
                    MessengerCircleAction(Icons.Rounded.AutoAwesome, "ملخّص", Color(0xFFF59E0B)) {
                        showChatInfoSheet = false
                        showCatchUpSheet = true
                    }
                    MessengerCircleAction(Icons.Rounded.Insights, "الوسائط", Color(0xFF10B981)) {
                        showChatInfoSheet = false
                        showMediaInsightsSheet = true
                    }
                    MessengerCircleAction(Icons.Rounded.Search, "بحث", palette.text) {
                        showChatInfoSheet = false
                        showInChatSearch = true
                    }
                }

                HorizontalDivider(color = palette.border)

                if (vanishMode) {
                    SheetActionRow(Icons.Rounded.VisibilityOff, "إيقاف الإخفاء المحلي القديم ⚠️", tint = Color(0xFFF59E0B)) {
                        vm.toggleVanishMode(chat.id)
                        showChatInfoSheet = false
                    }
                } else {
                    SheetActionRow(Icons.Rounded.VisibilityOff, "الرسائل المؤقتة معطّلة (لا يوجد حذف سحابي بعد)", tint = palette.muted) {
                        Toast.makeText(
                            context,
                            "معطّل حالياً: لا يحذف الرسائل من الخادم أو من جهاز الطرف الآخر.",
                            Toast.LENGTH_LONG,
                        ).show()
                    }
                }
                SheetActionRow(Icons.Rounded.BubbleChart, "فتح كفقاعة محادثة عائمة", tint = accentTint) {
                    vm.openChatBubble(chat)
                    showChatInfoSheet = false
                }
                SheetActionRow(Icons.Rounded.Schedule, "الرسائل المجدولة والموقع والبطاقات ⏰", tint = Color(0xFFF59E0B)) {
                    showChatInfoSheet = false
                    showPlusPowerSheet = true
                }
                if (chat.isGroup && chat.groupInfo != null) {
                    SheetActionRow(Icons.Rounded.Groups, "إدارة المجموعة والأعضاء", tint = accentTint) {
                        showChatInfoSheet = false
                        showGroupMgmt = true
                    }
                }
                SheetActionRow(Icons.Rounded.VerifiedUser, "التحقق من رقم الأمان", tint = Color(0xFF10B981)) {
                    showChatInfoSheet = false
                    showSafetySheet = true
                    safetyLoading = true
                    coroutineScope.launch {
                        safetyInfo = vm.loadSafetyNumberForChat(chat.id)
                        safetyLoading = false
                    }
                }
                SheetActionRow(Icons.Rounded.Timer, if (chat.disappearingSeconds == null) strings.disappearing24h else strings.disappearingOff) {
                    vm.setChatDisappearing24h(chat.id, chat.disappearingSeconds == null)
                    showChatInfoSheet = false
                }
                SheetActionRow(if (chat.muted) Icons.Rounded.NotificationsActive else Icons.Rounded.NotificationsOff, if (chat.muted) strings.unmuteChat else strings.muteChat) {
                    vm.setChatMuted(chat.id, !chat.muted)
                    showChatInfoSheet = false
                }
                SheetActionRow(Icons.Rounded.Delete, strings.deleteChat, tint = palette.danger) {
                    vm.deleteChat(chat.id)
                    showChatInfoSheet = false
                    onBack()
                }
            }
        }
    }

    // Forward Message Sheet
    forwardMsg?.let { msgToForward ->
        val destinations = state.chats.filter { it.id != chatId && !it.hidden }
        ModalBottomSheet(onDismissRequest = { forwardMsg = null }, containerColor = palette.surface) {
            Column(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 18.dp).padding(bottom = 26.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(strings.forwardSheetTitle, style = MaterialTheme.typography.titleMedium, color = palette.text)
                destinations.forEach { dest ->
                    Surface(
                        onClick = { vm.forwardMessage(chatId, msgToForward.id, dest.id); forwardMsg = null },
                        shape = RoundedCornerShape(14.dp),
                        color = palette.elevated,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(modifier = Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            AvatarBadge(name = dest.name, colorHex = dest.avatarColorHex, size = 38.dp)
                            Column {
                                Text(dest.name, style = MaterialTheme.typography.titleMedium, color = palette.text)
                                Text(dest.handle, style = MaterialTheme.typography.bodySmall, color = palette.muted)
                            }
                        }
                    }
                }
            }
        }
    }

    // E2EE Safety Number Sheet
    if (showSafetySheet && chat != null) {
        ModalBottomSheet(onDismissRequest = { showSafetySheet = false }, containerColor = palette.surface) {
            Column(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 18.dp).padding(bottom = 26.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text("التحقق من رقم الأمان", style = MaterialTheme.typography.titleLarge, color = palette.text)
                if (safetyLoading) {
                    CircularProgressIndicator(color = accentTint, modifier = Modifier.padding(24.dp))
                } else {
                    val info = safetyInfo
                    if (info == null) {
                        SirajStatusBanner(message = "الطرف الآخر (${chat.handle}) لم يفعّل مفاتيح التشفير المتقدم على جهازه بعد.")
                        Text("بصمة جهازك: ${vm.localIdentityShortFingerprint()}", fontFamily = FontFamily.Monospace, style = MaterialTheme.typography.bodySmall, color = palette.muted)
                    } else {
                        if (info.keyChangedWarning) {
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = palette.danger.copy(alpha = 0.14f),
                                border = BorderStroke(1.dp, palette.danger.copy(alpha = 0.6f)),
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Text(
                                    text = "⚠️ تحذير أمني: تغيّر مفتاح الهوية الخاص بـ ${info.peerHandle} منذ آخر تحقق! تأكد من تطابق رقم الأمان مع الطرف الآخر عبر قناة مستقلة قبل إرسال معلومات حساسة.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = palette.danger,
                                    fontWeight = FontWeight.SemiBold,
                                    modifier = Modifier.padding(12.dp),
                                )
                            }
                        }
                        SirajQrShareCard(
                            value = info.qrPayload,
                            title = "QR رقم الأمان",
                            subtitle = info.peerHandle,
                            shareMessage = "رقم الأمان للتحقق مع ${info.peerHandle}: ${info.formatted60Digits}",
                        )
                        Text(info.formatted60Digits, fontFamily = FontFamily.Monospace, style = MaterialTheme.typography.titleMedium, color = palette.text, textAlign = TextAlign.Center)
                        Button(
                            onClick = {
                                vm.markPeerSafetyNumberVerified(info.peerHandle, info.formatted60Digits)
                                safetyInfo = info.copy(peerVerified = true, keyChangedWarning = false)
                            },
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Text(if (info.peerVerified) "الهوية موثّقة ✓" else "تأكيد تطابق الرقم")
                        }
                    }
                }
            }
        }
    }

    viewerImage?.let { img -> FullScreenImageViewerDialog(attachment = img, onDismiss = { viewerImage = null }) }

    if (showGroupMgmt && chat != null && chat.groupInfo != null) {
        GroupManagementSheet(vm = vm, chat = chat, onDismiss = { showGroupMgmt = false })
    }
    if (showPollSheet) {
        RebornPollComposerSheet(onDismiss = { showPollSheet = false }, onCreatePoll = { q, opts -> vm.sendPoll(chatId, q, opts) })
    }
    if (showCustomizationSheet && chat != null) {
        RebornChatCustomizationSheet(
            chat = chat,
            customization = custom,
            onDismiss = { showCustomizationSheet = false },
            onSelectTheme = { vm.setChatTheme(chatId, it) },
            onSaveNickname = { vm.setChatNickname(chatId, it) },
            onSelectQuickEmoji = { vm.setChatQuickReaction(chatId, it) },
            onToggleVanishMode = { vm.toggleVanishMode(chatId) },
            onOpenChatBubble = { vm.openChatBubble(chat) },
            onTestScreenshotRoast = { vm.previewScreenshotRoast() },
        )
    }
    if (showStickersSheet) {
        RebornStickerAndQuickReplySheet(
            quickReplies = quickReplies,
            theme = chatTheme,
            onDismiss = { showStickersSheet = false },
            onSendSticker = { vm.sendSticker(chatId, it) },
            onUseQuickReply = { txt -> draft = if (draft.isBlank()) txt else "$draft $txt" },
            onAddQuickReply = { sc, body -> vm.addQuickReplyTemplate(sc, body) },
            onDeleteQuickReply = { vm.deleteQuickReplyTemplate(it) },
        )
    }
    if (showPlusPowerSheet) {
        RebornScheduleAndShareSheet(
            chatId = chatId,
            initialDraft = draft,
            scheduledForChat = scheduledMessages.filter { it.chatId == chatId },
            allChats = state.chats,
            theme = chatTheme,
            onDismiss = { showPlusPowerSheet = false },
            onSchedule = { txt, mins, eff ->
                vm.scheduleMessage(chatId, txt, mins, eff)
                if (txt == draft) draft = ""
            },
            onSendScheduledNow = { vm.sendScheduledNow(it) },
            onCancelScheduled = { vm.cancelScheduledMessage(it) },
            onSendViewOnce = { vm.sendViewOnceMessage(chatId, it) },
            onSendLocation = { lbl, lat, lng -> vm.sendLocationPin(chatId, lbl, lat, lng) },
            onSendContact = { nm, hdl -> vm.sendContactCard(chatId, nm, hdl) },
        )
    }
    if (showMediaInsightsSheet && chat != null) {
        RebornMediaLinksAndInsightsSheet(
            chat = chat,
            theme = chatTheme,
            cacheSizeBytes = vm.computeLocalCacheSizeBytes(),
            onClearCache = { vm.clearLocalCache() },
            onDismiss = { showMediaInsightsSheet = false },
        )
    }
    if (showCatchUpSheet && chat != null) {
        RebornCatchUpSummarySheet(
            chatName = peerDisplayName,
            messages = allMessages,
            theme = chatTheme,
            onDismiss = { showCatchUpSheet = false },
        )
    }
    reminderTargetMsg?.let { rMsg ->
        RebornReminderPickerSheet(
            previewText = rMsg.text,
            theme = chatTheme,
            onDismiss = { reminderTargetMsg = null },
            onPickMinutes = { mins ->
                vm.addMessageReminder(chatId, rMsg.id, rMsg.text, mins)
                Toast.makeText(context, "تم ضبط التذكير بنجاح ⏰", Toast.LENGTH_SHORT).show()
            },
        )
    }
}

@Composable
private fun MessengerCircleAction(
    icon: ImageVector,
    label: String,
    tint: Color,
    onClick: () -> Unit,
) {
    val palette = LocalSirajPalette.current
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(5.dp),
        modifier = Modifier.clickable(onClick = onClick),
    ) {
        Box(
            modifier = Modifier
                .size(46.dp)
                .clip(CircleShape)
                .background(palette.elevated),
            contentAlignment = Alignment.Center,
        ) {
            Icon(icon, contentDescription = label, tint = tint, modifier = Modifier.size(22.dp))
        }
        Text(label, style = MaterialTheme.typography.labelSmall, color = palette.text)
    }
}
