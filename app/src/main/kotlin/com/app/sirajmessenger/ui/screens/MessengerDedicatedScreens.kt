package com.app.sirajmessenger.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.CallMade
import androidx.compose.material.icons.automirrored.rounded.CallReceived
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Alarm
import androidx.compose.material.icons.rounded.Archive
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.AutoStories
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.CloudDone
import androidx.compose.material.icons.rounded.Forum
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Menu
import androidx.compose.material.icons.rounded.PersonAdd
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material.icons.rounded.WifiTethering
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.content.ContextCompat
import com.app.sirajmessenger.SirajViewModel
import com.app.sirajmessenger.data.model.CallLogStatus
import com.app.sirajmessenger.data.model.CallType
import com.app.sirajmessenger.data.model.SocialStory
import com.app.sirajmessenger.ui.components.AvatarBadge
import com.app.sirajmessenger.ui.theme.LocalSirajPalette
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private val STORY_BG_COLORS = listOf(
    0xFF0084FFL,
    0xFF7C3AEDL,
    0xFFEC4899L,
    0xFF059669L,
    0xFFD97706L,
    0xFF1E293BL,
)

/**
 * Authentic Facebook Messenger Slide-In Navigation Drawer (opened via Hamburger ☰).
 */
@Composable
fun MessengerSideDrawerContent(
    vm: SirajViewModel,
    currentRoute: String?,
    onCloseDrawer: () -> Unit,
    onNavigateRoute: (String) -> Unit,
    onOpenArchivedFilter: () -> Unit,
) {
    val palette = LocalSirajPalette.current
    val state by vm.state.collectAsState()
    val customizations by vm.chatCustomizations.collectAsState()
    val scheduled by vm.scheduledMessages.collectAsState()
    val reminders by vm.reminders.collectAsState()

    val unreadChats = state.chats.filter { !it.hidden && !it.muted }.sumOf { it.unreadCount }
    val archivedCount = customizations.values.count { it.archivedChat }

    ModalDrawerSheet(
        drawerContainerColor = palette.surface,
        modifier = Modifier.width(310.dp),
    ) {
        Column(
            modifier = Modifier
                .fillMaxHeight()
                .statusBarsPadding()
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 14.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            // Top Messenger Profile Row + Settings Gear
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Box(modifier = Modifier.clickable { onCloseDrawer(); onNavigateRoute("profile") }) {
                    AvatarBadge(
                        name = state.profile.name.ifBlank { "س" },
                        colorHex = 0xFF0084FFL,
                        size = 46.dp,
                    )
                }
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .clickable { onCloseDrawer(); onNavigateRoute("profile") },
                ) {
                    Text(
                        text = state.profile.name.ifBlank { "حساب سراج ريبورن" },
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = palette.text,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = if (state.profile.sirajId.isNotBlank()) "@${state.profile.sirajId}" else "متصل بشبكة سراج",
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.muted,
                    )
                }
                IconButton(
                    onClick = { onCloseDrawer(); onNavigateRoute("settings") },
                    modifier = Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(palette.elevated),
                ) {
                    Icon(Icons.Rounded.Settings, contentDescription = "الإعدادات", tint = palette.text, modifier = Modifier.size(20.dp))
                }
            }

            MessengerDrawerRow(
                icon = Icons.Rounded.Forum,
                label = "الدردشات",
                badge = if (unreadChats > 0) "$unreadChats" else null,
                selected = currentRoute == "chats",
                onClick = { onCloseDrawer(); onNavigateRoute("chats") },
            )
            MessengerDrawerRow(
                icon = Icons.Rounded.AutoStories,
                label = "القصص والمجتمع",
                selected = currentRoute == "community",
                onClick = { onCloseDrawer(); onNavigateRoute("community") },
            )
            MessengerDrawerRow(
                icon = Icons.Rounded.Videocam,
                label = "المكالمات الصوتية والمرئية",
                selected = currentRoute == "calls",
                onClick = { onCloseDrawer(); onNavigateRoute("calls") },
            )
            MessengerDrawerRow(
                icon = Icons.Rounded.Groups,
                label = "الأشخاص النشطون",
                selected = currentRoute == "people",
                onClick = { onCloseDrawer(); onNavigateRoute("people") },
            )
            MessengerDrawerRow(
                icon = Icons.Rounded.Archive,
                label = "الدردشات المؤرشفة",
                badge = if (archivedCount > 0) "$archivedCount" else null,
                selected = false,
                onClick = {
                    onCloseDrawer()
                    onOpenArchivedFilter()
                    onNavigateRoute("chats")
                },
            )

            HorizontalDivider(color = palette.border, modifier = Modifier.padding(vertical = 8.dp))
            Text(
                text = "أدوات سراج ريبورن المتقدمة",
                style = MaterialTheme.typography.labelMedium,
                color = palette.muted,
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
            )

            MessengerDrawerRow(
                icon = Icons.Rounded.WifiTethering,
                label = "قريب منك (Wi-Fi LAN & BT)",
                tint = Color(0xFF10B981),
                selected = currentRoute == "lan",
                onClick = { onCloseDrawer(); onNavigateRoute("lan") },
            )
            MessengerDrawerRow(
                icon = Icons.Rounded.Lock,
                label = "الخزينة + درع الـ 100 رسالة",
                tint = Color(0xFFEC4899),
                selected = currentRoute == "vault",
                onClick = { onCloseDrawer(); onNavigateRoute("vault") },
            )
            MessengerDrawerRow(
                icon = Icons.Rounded.AutoAwesome,
                label = "المساعد الذكي (AI Studio)",
                tint = Color(0xFF7C3AED),
                selected = currentRoute == "ai-assistant",
                onClick = { onCloseDrawer(); onNavigateRoute("ai-assistant") },
            )
            MessengerDrawerRow(
                icon = Icons.Rounded.Schedule,
                label = "الرسائل المجدولة",
                badge = if (scheduled.isNotEmpty()) "${scheduled.size}" else null,
                tint = Color(0xFFF59E0B),
                selected = false,
                onClick = { onCloseDrawer(); onNavigateRoute("chats") },
            )
            MessengerDrawerRow(
                icon = Icons.Rounded.Alarm,
                label = "التذكيرات النشطة",
                badge = if (reminders.isNotEmpty()) "${reminders.size}" else null,
                tint = palette.primary,
                selected = false,
                onClick = { onCloseDrawer(); onNavigateRoute("chats") },
            )
            MessengerDrawerRow(
                icon = Icons.Rounded.CloudDone,
                label = "حساب سراج السحابي",
                tint = palette.primary,
                selected = currentRoute == "account",
                onClick = { onCloseDrawer(); onNavigateRoute("account") },
            )
        }
    }
}

@Composable
private fun MessengerDrawerRow(
    icon: ImageVector,
    label: String,
    badge: String? = null,
    tint: Color? = null,
    selected: Boolean = false,
    onClick: () -> Unit,
) {
    val palette = LocalSirajPalette.current
    val fg = tint ?: if (selected) palette.primary else palette.text
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(if (selected) palette.primarySoft else Color.Transparent)
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Box(
            modifier = Modifier
                .size(36.dp)
                .clip(RoundedCornerShape(11.dp))
                .background(if (selected) palette.primary.copy(alpha = 0.2f) else palette.elevated),
            contentAlignment = Alignment.Center,
        ) {
            Icon(icon, contentDescription = null, tint = fg, modifier = Modifier.size(20.dp))
        }
        Text(
            text = label,
            style = MaterialTheme.typography.titleSmall,
            color = if (selected) palette.primary else palette.text,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
            modifier = Modifier.weight(1f),
        )
        if (badge != null) {
            Surface(
                shape = RoundedCornerShape(999.dp),
                color = palette.primary,
            ) {
                Text(
                    text = badge,
                    style = MaterialTheme.typography.labelSmall,
                    color = Color.White,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
                )
            }
        }
    }
}

/**
 * Authentic Facebook Messenger 2-Column Visual Stories Cards Grid (plus optional Feed toggle).
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MessengerStoriesGridScreen(
    vm: SirajViewModel,
    onOpenDrawer: () -> Unit,
) {
    val palette = LocalSirajPalette.current
    val state by vm.state.collectAsState()
    var showCreateStory by remember { mutableStateOf(false) }
    var viewingStory by remember { mutableStateOf<SocialStory?>(null) }
    var storyDraft by remember { mutableStateOf("") }
    var storyColorHex by remember { mutableLongStateOf(STORY_BG_COLORS.first()) }
    var subTab by remember { mutableIntStateOf(0) } // 0 = Messenger 2-Column Stories Grid, 1 = Community Feed

    if (subTab == 1) {
        Column(modifier = Modifier.fillMaxSize().background(palette.background)) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .statusBarsPadding()
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(onClick = onOpenDrawer, modifier = Modifier.size(38.dp).clip(CircleShape).background(palette.elevated)) {
                    Icon(Icons.Rounded.Menu, contentDescription = "القائمة", tint = palette.text)
                }
                Surface(onClick = { subTab = 0 }, shape = RoundedCornerShape(999.dp), color = palette.elevated) {
                    Text("القصص (24س)", style = MaterialTheme.typography.labelLarge, color = palette.muted, modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp))
                }
                Surface(onClick = { subTab = 1 }, shape = RoundedCornerShape(999.dp), color = palette.primary) {
                    Text("المنشورات", style = MaterialTheme.typography.labelLarge, color = Color.White, modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp))
                }
            }
            Box(modifier = Modifier.weight(1f)) {
                CommunityScreen(vm = vm)
            }
        }
        return
    }

    val activeStories = remember(state.stories) {
        val now = System.currentTimeMillis()
        state.stories.filter { it.expiresAtMs > now }
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(palette.background)
            .statusBarsPadding(),
        contentPadding = PaddingValues(start = 14.dp, end = 14.dp, top = 10.dp, bottom = 92.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    IconButton(
                        onClick = onOpenDrawer,
                        modifier = Modifier.size(38.dp).clip(CircleShape).background(palette.elevated),
                    ) {
                        Icon(Icons.Rounded.Menu, contentDescription = "القائمة", tint = palette.text)
                    }
                    Text("القصص", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.ExtraBold, color = palette.text)
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Surface(onClick = { subTab = 1 }, shape = RoundedCornerShape(999.dp), color = palette.elevated) {
                        Text("المنشورات", style = MaterialTheme.typography.labelMedium, color = palette.text, modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp))
                    }
                    IconButton(
                        onClick = { showCreateStory = true },
                        modifier = Modifier.size(38.dp).clip(CircleShape).background(palette.primary),
                    ) {
                        Icon(Icons.Rounded.Add, contentDescription = "إضافة قصة", tint = Color.White)
                    }
                }
            }
        }

        // Authentic Messenger 2-Column Visual Story Cards Grid!
        val cards: List<SocialStory?> = listOf(null) + activeStories
        items(cards.chunked(2)) { rowItems ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                rowItems.forEach { story ->
                    if (story == null) {
                        // First Card: "إضافة إلى قصتك"
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(225.dp)
                                .clip(RoundedCornerShape(20.dp))
                                .background(
                                    Brush.verticalGradient(
                                        listOf(Color(0xFF0084FF), Color(0xFF7C3AED)),
                                    ),
                                )
                                .clickable { showCreateStory = true }
                                .padding(14.dp),
                        ) {
                            Box(
                                modifier = Modifier
                                    .align(Alignment.TopStart)
                                    .size(40.dp)
                                    .clip(CircleShape)
                                    .background(Color.White),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(Icons.Rounded.Add, contentDescription = null, tint = Color(0xFF0084FF), modifier = Modifier.size(24.dp))
                            }
                            Text(
                                text = "إضافة إلى\nقصتك",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = Color.White,
                                modifier = Modifier.align(Alignment.BottomStart),
                            )
                        }
                    } else {
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(225.dp)
                                .clip(RoundedCornerShape(20.dp))
                                .background(
                                    Brush.verticalGradient(
                                        listOf(Color(story.bgColorHex), Color(story.bgColorHex).copy(alpha = 0.72f)),
                                    ),
                                )
                                .clickable {
                                    vm.markStoryViewed(story.id)
                                    viewingStory = story
                                }
                                .padding(12.dp),
                        ) {
                            Box(
                                modifier = Modifier
                                    .align(Alignment.TopStart)
                                    .size(42.dp)
                                    .clip(CircleShape)
                                    .border(2.5.dp, if (story.viewed) Color.White.copy(alpha = 0.45f) else Color(0xFF0084FF), CircleShape)
                                    .padding(3.dp),
                            ) {
                                AvatarBadge(name = story.authorName, colorHex = 0xFF1E293BL, size = 36.dp)
                            }
                            Text(
                                text = story.text,
                                style = MaterialTheme.typography.titleMedium,
                                color = Color.White,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 4,
                                overflow = TextOverflow.Ellipsis,
                                textAlign = TextAlign.Center,
                                modifier = Modifier
                                    .align(Alignment.Center)
                                    .padding(horizontal = 6.dp),
                            )
                            Text(
                                text = story.authorName,
                                style = MaterialTheme.typography.labelLarge,
                                color = Color.White,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.align(Alignment.BottomStart),
                            )
                        }
                    }
                }
                if (rowItems.size == 1) {
                    Spacer(Modifier.weight(1f))
                }
            }
        }
    }

    if (showCreateStory) {
        ModalBottomSheet(onDismissRequest = { showCreateStory = false }, containerColor = palette.surface) {
            Column(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 18.dp).padding(bottom = 28.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text("إنشاء قصة (تختفي خلال 24 ساعة)", style = MaterialTheme.typography.titleLarge, color = palette.text)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    items(STORY_BG_COLORS) { hex ->
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(CircleShape)
                                .background(Color(hex))
                                .border(if (storyColorHex == hex) 3.dp else 1.dp, palette.text, CircleShape)
                                .clickable { storyColorHex = hex },
                        )
                    }
                }
                OutlinedTextField(
                    value = storyDraft,
                    onValueChange = { storyDraft = it },
                    placeholder = { Text("شارك لحظتك الآن...") },
                    minLines = 3,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.fillMaxWidth(),
                )
                Button(
                    onClick = {
                        if (storyDraft.isNotBlank()) {
                            vm.publishStory(storyDraft, storyColorHex)
                            storyDraft = ""
                            showCreateStory = false
                        }
                    },
                    enabled = storyDraft.isNotBlank(),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text("نشر القصة الآن")
                }
            }
        }
    }

    viewingStory?.let { st ->
        Dialog(
            onDismissRequest = { viewingStory = null },
            properties = DialogProperties(usePlatformDefaultWidth = false),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color(st.bgColorHex))
                    .statusBarsPadding()
                    .padding(18.dp),
            ) {
                Column(modifier = Modifier.align(Alignment.TopCenter).fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    LinearProgressIndicator(progress = { 1f }, color = Color.White, trackColor = Color.White.copy(alpha = 0.3f), modifier = Modifier.fillMaxWidth())
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            AvatarBadge(name = st.authorName, colorHex = 0xFF1E293BL, size = 40.dp)
                            Column {
                                Text(st.authorName, style = MaterialTheme.typography.titleMedium, color = Color.White, fontWeight = FontWeight.Bold)
                                Text(st.authorHandle, style = MaterialTheme.typography.labelSmall, color = Color.White.copy(alpha = 0.8f))
                            }
                        }
                        IconButton(onClick = { viewingStory = null }) {
                            Icon(Icons.Rounded.Close, contentDescription = "إغلاق", tint = Color.White)
                        }
                    }
                }
                Text(
                    text = st.text,
                    style = MaterialTheme.typography.headlineMedium,
                    color = Color.White,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.align(Alignment.Center).padding(20.dp),
                )
            }
        }
    }
}

/**
 * Authentic Facebook Messenger Dedicated Calls Tab.
 */
@Composable
fun MessengerCallsScreen(
    vm: SirajViewModel,
    onOpenDrawer: () -> Unit,
    onOpenActiveCall: () -> Unit,
) {
    val palette = LocalSirajPalette.current
    val context = LocalContext.current
    val state by vm.state.collectAsState()
    val fmt = remember { SimpleDateFormat("dd/MM HH:mm", Locale.getDefault()) }

    var pendingCall by remember { mutableStateOf<Pair<String, CallType>?>(null) }
    val permLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { res ->
        val p = pendingCall
        pendingCall = null
        if (p != null && res[Manifest.permission.RECORD_AUDIO] == true) {
            vm.startCall(p.first, p.second)
            onOpenActiveCall()
        }
    }

    fun launchCall(chatId: String, type: CallType) {
        val hasMic = ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
        val hasCam = type == CallType.AUDIO || ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED
        if (hasMic && hasCam) {
            vm.startCall(chatId, type)
            onOpenActiveCall()
        } else {
            pendingCall = chatId to type
            permLauncher.launch(
                if (type == CallType.VIDEO) arrayOf(Manifest.permission.RECORD_AUDIO, Manifest.permission.CAMERA)
                else arrayOf(Manifest.permission.RECORD_AUDIO),
            )
        }
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(palette.background)
            .statusBarsPadding(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 10.dp, bottom = 92.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                IconButton(
                    onClick = onOpenDrawer,
                    modifier = Modifier.size(38.dp).clip(CircleShape).background(palette.elevated),
                ) {
                    Icon(Icons.Rounded.Menu, contentDescription = "القائمة", tint = palette.text)
                }
                Text("المكالمات", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.ExtraBold, color = palette.text)
            }
        }

        if (state.chats.isNotEmpty()) {
            item {
                Text("اتصال سريع (WebRTC)", style = MaterialTheme.typography.labelLarge, color = palette.muted)
            }
            item {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    items(state.chats.filter { !it.hidden }.take(10), key = { "qc_${it.id}" }) { chat ->
                        Surface(
                            shape = RoundedCornerShape(18.dp),
                            color = palette.surface,
                            border = BorderStroke(1.dp, palette.border),
                        ) {
                            Column(
                                modifier = Modifier.padding(12.dp).width(92.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                AvatarBadge(name = chat.name, colorHex = chat.avatarColorHex, size = 46.dp)
                                Text(chat.name, style = MaterialTheme.typography.labelMedium, color = palette.text, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    IconButton(
                                        onClick = { launchCall(chat.id, CallType.AUDIO) },
                                        modifier = Modifier.size(32.dp).clip(CircleShape).background(palette.elevated),
                                    ) {
                                        Icon(Icons.Rounded.Call, contentDescription = "صوت", tint = Color(0xFF22C55E), modifier = Modifier.size(16.dp))
                                    }
                                    IconButton(
                                        onClick = { launchCall(chat.id, CallType.VIDEO) },
                                        modifier = Modifier.size(32.dp).clip(CircleShape).background(palette.elevated),
                                    ) {
                                        Icon(Icons.Rounded.Videocam, contentDescription = "فيديو", tint = palette.primary, modifier = Modifier.size(16.dp))
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        item {
            Text("الأخيرة (${state.callHistory.size})", style = MaterialTheme.typography.labelLarge, color = palette.muted)
        }

        if (state.callHistory.isEmpty()) {
            item {
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = palette.surface,
                    border = BorderStroke(1.dp, palette.border),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier.padding(22.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Icon(Icons.Rounded.Videocam, contentDescription = null, tint = palette.primary, modifier = Modifier.size(36.dp))
                        Text("لا توجد مكالمات مسجلة بعد", style = MaterialTheme.typography.titleMedium, color = palette.text)
                        Text("ابدأ مكالمة صوتية أو مرئية مشفّرة عبر WebRTC مع أي صديق على سراج أو سراج ريبورن.", style = MaterialTheme.typography.bodySmall, color = palette.muted, textAlign = TextAlign.Center)
                    }
                }
            }
        } else {
            items(state.callHistory, key = { it.id }) { call ->
                val isMissed = call.status == CallLogStatus.MISSED || call.status == CallLogStatus.DECLINED
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .clickable { launchCall(call.conversationId, call.type) }
                        .padding(vertical = 8.dp, horizontal = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    AvatarBadge(name = call.peerName, colorHex = 0xFF0084FFL, size = 48.dp)
                    Column(modifier = Modifier.weight(1f)) {
                        Text(call.peerName, style = MaterialTheme.typography.titleMedium, color = if (isMissed) palette.danger else palette.text)
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            Icon(
                                imageVector = if (call.outgoing) Icons.AutoMirrored.Rounded.CallMade else Icons.AutoMirrored.Rounded.CallReceived,
                                contentDescription = null,
                                tint = if (isMissed) palette.danger else Color(0xFF22C55E),
                                modifier = Modifier.size(14.dp),
                            )
                            Text(
                                text = "${if (call.type == CallType.VIDEO) "فيديو" else "صوتية"} · ${fmt.format(Date(call.startedAtMs))}",
                                style = MaterialTheme.typography.bodySmall,
                                color = palette.muted,
                            )
                        }
                    }
                    IconButton(
                        onClick = { launchCall(call.conversationId, call.type) },
                        modifier = Modifier.size(38.dp).clip(CircleShape).background(palette.elevated),
                    ) {
                        Icon(
                            imageVector = if (call.type == CallType.VIDEO) Icons.Rounded.Videocam else Icons.Rounded.Call,
                            contentDescription = "معاودة الاتصال",
                            tint = palette.primary,
                            modifier = Modifier.size(19.dp),
                        )
                    }
                }
            }
        }
    }
}

/**
 * Authentic Facebook Messenger People / Active Now Tab.
 */
@Composable
fun MessengerPeopleScreen(
    vm: SirajViewModel,
    onOpenDrawer: () -> Unit,
    onOpenChat: (String) -> Unit,
    onOpenAddFriend: () -> Unit,
) {
    val palette = LocalSirajPalette.current
    val state by vm.state.collectAsState()
    val bubbleNotes by vm.bubbleNotes.collectAsState()
    val customizations by vm.chatCustomizations.collectAsState()
    val notesByHandle = remember(bubbleNotes) { bubbleNotes.associateBy { it.authorHandle } }
    val contacts = remember(state.chats) { state.chats.filter { !it.hidden } }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(palette.background)
            .statusBarsPadding(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 10.dp, bottom = 92.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    IconButton(
                        onClick = onOpenDrawer,
                        modifier = Modifier.size(38.dp).clip(CircleShape).background(palette.elevated),
                    ) {
                        Icon(Icons.Rounded.Menu, contentDescription = "القائمة", tint = palette.text)
                    }
                    Text("الأشخاص", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.ExtraBold, color = palette.text)
                }
                IconButton(
                    onClick = onOpenAddFriend,
                    modifier = Modifier.size(38.dp).clip(CircleShape).background(palette.elevated),
                ) {
                    Icon(Icons.Rounded.PersonAdd, contentDescription = "إضافة صديق", tint = palette.primary)
                }
            }
        }

        item {
            Text("النشطون الآن (${contacts.size})", style = MaterialTheme.typography.labelLarge, color = palette.muted)
        }

        if (contacts.isEmpty()) {
            item {
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = palette.surface,
                    border = BorderStroke(1.dp, palette.border),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier.padding(22.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Text("أضف أصدقاءك من سراج أو سراج ريبورن", style = MaterialTheme.typography.titleMedium, color = palette.text)
                        Button(onClick = onOpenAddFriend, shape = RoundedCornerShape(14.dp)) {
                            Icon(Icons.Rounded.PersonAdd, contentDescription = null, modifier = Modifier.size(18.dp))
                            Text(" إضافة صديق بالمعرّف أو QR")
                        }
                    }
                }
            }
        } else {
            items(contacts, key = { "ppl_${it.id}" }) { chat ->
                val display = customizations[chat.id]?.nickname?.takeIf { it.isNotBlank() } ?: chat.name
                val note = notesByHandle[chat.handle]
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .clickable { onOpenChat(chat.id) }
                        .padding(vertical = 8.dp, horizontal = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Box {
                        AvatarBadge(name = display, colorHex = chat.avatarColorHex, size = 48.dp)
                        Box(
                            modifier = Modifier
                                .align(Alignment.BottomEnd)
                                .size(14.dp)
                                .clip(CircleShape)
                                .background(Color(0xFF22C55E))
                                .border(2.5.dp, palette.background, CircleShape),
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(display, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold, color = palette.text)
                        Text(
                            text = if (note != null) "${note.moodEmoji} ${note.text}" else "نشط الآن · ${chat.handle}",
                            style = MaterialTheme.typography.bodySmall,
                            color = palette.muted,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    Surface(
                        onClick = {
                            vm.sendMessage(chat.id, "👋")
                            onOpenChat(chat.id)
                        },
                        shape = CircleShape,
                        color = palette.elevated,
                        modifier = Modifier.size(38.dp),
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text("👋", fontSize = 18.sp)
                        }
                    }
                }
            }
        }
    }
}
