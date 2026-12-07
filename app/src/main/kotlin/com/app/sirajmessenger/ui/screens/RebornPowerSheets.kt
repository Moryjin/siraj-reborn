package com.app.sirajmessenger.ui.screens

import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.Alarm
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.CleaningServices
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Insights
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.LooksOne
import androidx.compose.material.icons.rounded.PermMedia
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.app.sirajmessenger.data.model.ChatMessage
import com.app.sirajmessenger.data.model.ChatThread
import com.app.sirajmessenger.data.model.MediaAttachmentType
import com.app.sirajmessenger.data.model.QuickReplyTemplate
import com.app.sirajmessenger.data.model.RebornAnalyticsEngine
import com.app.sirajmessenger.data.model.RebornChatTheme
import com.app.sirajmessenger.data.model.RebornMessageEffect
import com.app.sirajmessenger.data.model.RebornPowerCatalog
import com.app.sirajmessenger.data.model.RebornSticker
import com.app.sirajmessenger.data.model.RebornWireCodec
import com.app.sirajmessenger.data.model.ScheduledMessage
import com.app.sirajmessenger.data.model.SirajMediaWireCodec
import com.app.sirajmessenger.ui.components.accentColor
import com.app.sirajmessenger.ui.theme.LocalSirajPalette
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RebornStickerAndQuickReplySheet(
    quickReplies: List<QuickReplyTemplate>,
    theme: RebornChatTheme,
    onDismiss: () -> Unit,
    onSendSticker: (RebornSticker) -> Unit,
    onUseQuickReply: (String) -> Unit,
    onAddQuickReply: (String, String) -> Unit,
    onDeleteQuickReply: (String) -> Unit,
) {
    val palette = LocalSirajPalette.current
    var tab by remember { mutableIntStateOf(0) } // 0 = Stickers, 1 = Quick Replies
    var activePackIdx by remember { mutableIntStateOf(0) }
    var newShort by remember { mutableStateOf("") }
    var newBody by remember { mutableStateOf("") }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = palette.surface,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 18.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                listOf("ملصقات سراج (24)", "الردود السريعة (/)").forEachIndexed { idx, label ->
                    val sel = tab == idx
                    Surface(
                        onClick = { tab = idx },
                        shape = RoundedCornerShape(14.dp),
                        color = if (sel) theme.accentColor() else palette.elevated,
                        modifier = Modifier.weight(1f),
                    ) {
                        Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(vertical = 10.dp)) {
                            Text(
                                text = label,
                                style = MaterialTheme.typography.labelLarge,
                                color = if (sel) Color.White else palette.text,
                            )
                        }
                    }
                }
            }

            if (tab == 0) {
                val packs = RebornPowerCatalog.stickerPacks
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(packs.indices.toList()) { idx ->
                        val active = idx == activePackIdx
                        Surface(
                            onClick = { activePackIdx = idx },
                            shape = RoundedCornerShape(999.dp),
                            color = if (active) theme.accentColor().copy(alpha = 0.2f) else palette.elevated,
                            border = BorderStroke(1.dp, if (active) theme.accentColor() else palette.border),
                        ) {
                            Text(
                                text = packs[idx].titleAr,
                                style = MaterialTheme.typography.labelMedium,
                                color = if (active) theme.accentColor() else palette.muted,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                            )
                        }
                    }
                }
                val stickers = packs[activePackIdx].stickers
                stickers.chunked(2).forEach { pair ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        pair.forEach { st ->
                            Surface(
                                onClick = {
                                    onSendSticker(st)
                                    onDismiss()
                                },
                                shape = RoundedCornerShape(18.dp),
                                color = palette.elevated,
                                border = BorderStroke(1.dp, Color(st.accentHex).copy(alpha = 0.45f)),
                                modifier = Modifier.weight(1f),
                            ) {
                                Column(
                                    modifier = Modifier.padding(12.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(4.dp),
                                ) {
                                    Text(st.glyph, fontSize = 34.sp)
                                    Text(st.title, style = MaterialTheme.typography.labelMedium, color = palette.text, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                            }
                        }
                    }
                }
            } else {
                Text("اضغط على أي قالب لإدراجه فوراً في المحادثة:", style = MaterialTheme.typography.bodySmall, color = palette.muted)
                quickReplies.forEach { tpl ->
                    Surface(
                        onClick = {
                            onUseQuickReply(tpl.text)
                            onDismiss()
                        },
                        shape = RoundedCornerShape(14.dp),
                        color = palette.elevated,
                        border = BorderStroke(1.dp, palette.border),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = theme.accentColor().copy(alpha = 0.16f),
                            ) {
                                Text(
                                    text = tpl.shortcut,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = theme.accentColor(),
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                )
                            }
                            Text(
                                text = tpl.text,
                                style = MaterialTheme.typography.bodyMedium,
                                color = palette.text,
                                modifier = Modifier.weight(1f),
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                            )
                            IconButton(onClick = { onDeleteQuickReply(tpl.id) }, modifier = Modifier.size(30.dp)) {
                                Icon(Icons.Rounded.Delete, contentDescription = "حذف", tint = palette.muted, modifier = Modifier.size(16.dp))
                            }
                        }
                    }
                }

                HorizontalDivider(color = palette.border)
                Text("إضافة قالب رد سريع جديد", style = MaterialTheme.typography.titleMedium, color = palette.text)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = newShort,
                        onValueChange = { newShort = it },
                        placeholder = { Text("/اختصار") },
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.weight(0.36f),
                    )
                    OutlinedTextField(
                        value = newBody,
                        onValueChange = { newBody = it },
                        placeholder = { Text("نص الرد السريع...") },
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.weight(0.64f),
                    )
                }
                Button(
                    onClick = {
                        if (newBody.isNotBlank()) {
                            onAddQuickReply(newShort, newBody)
                            newShort = ""
                            newBody = ""
                        }
                    },
                    enabled = newBody.isNotBlank(),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text("حفظ القالب الجديد")
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RebornScheduleAndShareSheet(
    chatId: String,
    initialDraft: String,
    scheduledForChat: List<ScheduledMessage>,
    allChats: List<ChatThread>,
    theme: RebornChatTheme,
    onDismiss: () -> Unit,
    onSchedule: (String, Int, RebornMessageEffect) -> Unit,
    onSendScheduledNow: (String) -> Unit,
    onCancelScheduled: (String) -> Unit,
    onSendViewOnce: (String) -> Unit,
    onSendLocation: (String, Double, Double) -> Unit,
    onSendContact: (String, String) -> Unit,
) {
    val palette = LocalSirajPalette.current
    val context = LocalContext.current
    var tab by remember { mutableIntStateOf(0) } // 0=Schedule, 1=ViewOnce, 2=Location & Contact
    var schedText by remember(initialDraft) { mutableStateOf(initialDraft) }
    var delayMins by remember { mutableIntStateOf(15) }
    var locLabel by remember { mutableStateOf("موقعي الآن") }
    val fmt = remember { SimpleDateFormat("HH:mm", Locale.getDefault()) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = palette.surface,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 18.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                listOf("جدولة ⏰", "إخفاء محلي ⚠️", "موقع / صديق").forEachIndexed { idx, lbl ->
                    val sel = tab == idx
                    Surface(
                        onClick = { tab = idx },
                        shape = RoundedCornerShape(14.dp),
                        color = if (sel) theme.accentColor() else palette.elevated,
                        modifier = Modifier.weight(1f),
                    ) {
                        Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(vertical = 10.dp)) {
                            Text(lbl, style = MaterialTheme.typography.labelMedium, color = if (sel) Color.White else palette.text)
                        }
                    }
                }
            }

            when (tab) {
                0 -> {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Rounded.Schedule, contentDescription = null, tint = theme.accentColor())
                        Text("جدولة رسالة عبر WorkManager", style = MaterialTheme.typography.titleLarge, color = palette.text)
                    }
                    Text(
                        "تُنفَّذ في الخلفية عبر Android WorkManager حتى بعد إغلاق التطبيق (التوقيت تقريبي تحت وضع توفير الطاقة Doze).",
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.muted,
                    )
                    OutlinedTextField(
                        value = schedText,
                        onValueChange = { schedText = it },
                        label = { Text("نص الرسالة المجدولة") },
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth(),
                    )
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(listOf(5 to "بعد 5 د", 15 to "بعد 15 د", 60 to "بعد ساعة", 180 to "بعد 3 ساعات", 720 to "بعد 12 ساعة")) { (mins, lbl) ->
                            val active = delayMins == mins
                            Surface(
                                onClick = { delayMins = mins },
                                shape = RoundedCornerShape(999.dp),
                                color = if (active) theme.accentColor().copy(alpha = 0.2f) else palette.elevated,
                                border = BorderStroke(1.dp, if (active) theme.accentColor() else palette.border),
                            ) {
                                Text(lbl, style = MaterialTheme.typography.labelMedium, color = if (active) theme.accentColor() else palette.muted, modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp))
                            }
                        }
                    }
                    Button(
                        onClick = {
                            if (schedText.isNotBlank()) {
                                onSchedule(schedText, delayMins, RebornMessageEffect.NONE)
                                Toast.makeText(context, "تمت جدولة الرسالة بنجاح ⏰", Toast.LENGTH_SHORT).show()
                                schedText = ""
                            }
                        },
                        enabled = schedText.isNotBlank(),
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = theme.accentColor()),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text("حفظ وجدولة الإرسال", fontWeight = FontWeight.Bold)
                    }

                    if (scheduledForChat.isNotEmpty()) {
                        HorizontalDivider(color = palette.border)
                        Text("الرسائل المجدولة في هذه المحادثة (${scheduledForChat.size})", style = MaterialTheme.typography.titleMedium, color = palette.text)
                        scheduledForChat.forEach { item ->
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = palette.elevated,
                                border = BorderStroke(1.dp, palette.border),
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Row(
                                    modifier = Modifier.padding(10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(item.text, style = MaterialTheme.typography.bodyMedium, color = palette.text, maxLines = 2, overflow = TextOverflow.Ellipsis)
                                        Text("موعد الإرسال: ${fmt.format(Date(item.scheduledForMs))}", style = MaterialTheme.typography.labelSmall, color = theme.accentColor())
                                    }
                                    IconButton(onClick = { onSendScheduledNow(item.id) }) {
                                        Icon(Icons.AutoMirrored.Rounded.Send, contentDescription = "إرسال الآن", tint = theme.accentColor())
                                    }
                                    IconButton(onClick = { onCancelScheduled(item.id) }) {
                                        Icon(Icons.Rounded.Delete, contentDescription = "إلغاء", tint = palette.danger)
                                    }
                                }
                            }
                        }
                    }
                }

                1 -> {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Rounded.LooksOne, contentDescription = null, tint = Color(0xFFF59E0B))
                        Text("الإخفاء المحلي المؤقت (معطّل حالياً)", style = MaterialTheme.typography.titleLarge, color = palette.text)
                    }
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = Color(0xFFF59E0B).copy(alpha = 0.14f),
                        border = BorderStroke(1.dp, Color(0xFFF59E0B).copy(alpha = 0.55f)),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(
                            text = "تحذير أمني: تم تعطيل إرسال رسائل «العرض لمرة واحدة» مؤقتاً لأن التطبيق لا يحذف النص فعلياً من خادم Supabase ولا من جهاز الطرف الآخر (ويظهر كنص عادي مقروء في Siraj v6.1.0). لا تستخدمه لمعلومات سرية حتى يُنفَّذ حذف خادمي وطرفي حقيقي.",
                            style = MaterialTheme.typography.bodySmall,
                            color = palette.text,
                            modifier = Modifier.padding(12.dp),
                        )
                    }
                    Button(
                        onClick = {},
                        enabled = false,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text("الإرسال معطّل حتى دعم الحذف الفعلي", fontWeight = FontWeight.Bold)
                    }
                }

                else -> {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Rounded.LocationOn, contentDescription = null, tint = theme.accentColor())
                        Text("مشاركة موقع جغرافي سريع", style = MaterialTheme.typography.titleMedium, color = palette.text)
                    }
                    OutlinedTextField(
                        value = locLabel,
                        onValueChange = { locLabel = it },
                        label = { Text("اسم المكان") },
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth(),
                    )
                    RebornPowerCatalog.quickLocationPresets.forEach { (presetName, lat, lng) ->
                        Surface(
                            onClick = {
                                onSendLocation(locLabel.ifBlank { presetName }, lat, lng)
                                onDismiss()
                            },
                            shape = RoundedCornerShape(14.dp),
                            color = palette.elevated,
                            border = BorderStroke(1.dp, palette.border),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Text("📍 $presetName", style = MaterialTheme.typography.bodyMedium, color = palette.text)
                                Text("إرسال", style = MaterialTheme.typography.labelMedium, color = theme.accentColor(), fontWeight = FontWeight.Bold)
                            }
                        }
                    }

                    val shareablePeers = allChats.filter { it.id != chatId && it.handle.isNotBlank() }.take(5)
                    if (shareablePeers.isNotEmpty()) {
                        HorizontalDivider(color = palette.border)
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Icon(Icons.Rounded.Person, contentDescription = null, tint = theme.accentColor())
                            Text("مشاركة بطاقة صديق", style = MaterialTheme.typography.titleMedium, color = palette.text)
                        }
                        shareablePeers.forEach { peer ->
                            Surface(
                                onClick = {
                                    onSendContact(peer.name, peer.handle)
                                    onDismiss()
                                },
                                shape = RoundedCornerShape(14.dp),
                                color = palette.elevated,
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Row(
                                    modifier = Modifier.padding(12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                ) {
                                    Column {
                                        Text(peer.name, style = MaterialTheme.typography.titleSmall, color = palette.text)
                                        Text(peer.handle, style = MaterialTheme.typography.bodySmall, color = palette.muted)
                                    }
                                    Text("مشاركة", style = MaterialTheme.typography.labelMedium, color = theme.accentColor(), fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RebornMediaLinksAndInsightsSheet(
    chat: ChatThread,
    theme: RebornChatTheme,
    cacheSizeBytes: Long,
    onClearCache: () -> Long,
    onDismiss: () -> Unit,
) {
    val palette = LocalSirajPalette.current
    val context = LocalContext.current
    var tab by remember { mutableIntStateOf(0) } // 0=Insights, 1=Media/Files, 2=Links, 3=Saved
    var liveCache by remember(cacheSizeBytes) { mutableStateOf(cacheSizeBytes) }

    val insights = remember(chat.messages) { RebornAnalyticsEngine.computeChatInsights(chat.messages) }
    val urls = remember(chat.messages) { RebornAnalyticsEngine.extractUrls(chat.messages) }
    val mediaMsgs = remember(chat.messages) { chat.messages.filter { it.attachment != null } }
    val savedMsgs = remember(chat.messages) { chat.messages.filter { it.saved || it.pinned } }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = palette.surface,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 18.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text("مركز الوسائط والإحصائيات — ${chat.name}", style = MaterialTheme.typography.titleLarge, color = palette.text)

            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(
                    listOf(
                        0 to "إحصائيات 📊",
                        1 to "الوسائط (${mediaMsgs.size})",
                        2 to "الروابط (${urls.size})",
                        3 to "المحفوظات (${savedMsgs.size})",
                    ),
                ) { (idx, lbl) ->
                    val active = tab == idx
                    Surface(
                        onClick = { tab = idx },
                        shape = RoundedCornerShape(999.dp),
                        color = if (active) theme.accentColor() else palette.elevated,
                    ) {
                        Text(lbl, style = MaterialTheme.typography.labelMedium, color = if (active) Color.White else palette.text, modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp))
                    }
                }
            }

            when (tab) {
                0 -> {
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                        InsightStatBox("إجمالي الرسائل", "${insights.totalMessages}", theme.accentColor(), Modifier.weight(1f))
                        InsightStatBox("إجمالي الكلمات", "${insights.totalWords}", palette.mint, Modifier.weight(1f))
                        InsightStatBox("ساعة الذروة", insights.peakHourLabel, Color(0xFFF59E0B), Modifier.weight(1f))
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                        InsightStatBox("رسائلك", "${insights.myMessages}", theme.accentColor(), Modifier.weight(1f))
                        InsightStatBox("رسائل الطرف", "${insights.peerMessages}", Color(0xFFEC4899), Modifier.weight(1f))
                        InsightStatBox("الأكثر تفاعلاً", insights.topEmoji ?: "—", Color(0xFFA855F7), Modifier.weight(1f))
                    }
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = palette.elevated,
                        border = BorderStroke(1.dp, palette.border),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text("تفاصيل المحتوى المشترك", style = MaterialTheme.typography.titleSmall, color = palette.text)
                            Text(
                                "صور: ${insights.imageCount} · صوتيات: ${insights.voiceCount} · ملفات: ${insights.fileCount} · استطلاعات: ${insights.pollCount} · روابط: ${insights.linkCount}",
                                style = MaterialTheme.typography.bodySmall,
                                color = palette.muted,
                            )
                        }
                    }
                    Surface(
                        onClick = {
                            val freed = onClearCache()
                            liveCache = 0L
                            Toast.makeText(context, "تم تحرير ${SirajMediaWireCodec.formatBytes(freed)} من الذاكرة المؤقتة", Toast.LENGTH_SHORT).show()
                        },
                        shape = RoundedCornerShape(16.dp),
                        color = palette.elevated,
                        border = BorderStroke(1.dp, palette.border),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            modifier = Modifier.padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Icon(Icons.Rounded.CleaningServices, contentDescription = null, tint = palette.mint)
                                Column {
                                    Text("تنظيف الكاش المحلي", style = MaterialTheme.typography.titleSmall, color = palette.text)
                                    Text("المساحة المؤقتة: ${SirajMediaWireCodec.formatBytes(liveCache)}", style = MaterialTheme.typography.bodySmall, color = palette.muted)
                                }
                            }
                            Text("تنظيف", color = palette.mint, fontWeight = FontWeight.Bold)
                        }
                    }
                }

                1 -> {
                    if (mediaMsgs.isEmpty()) {
                        Text("لا توجد صور أو صوتيات أو ملفات مشتركة في هذه المحادثة بعد.", style = MaterialTheme.typography.bodyMedium, color = palette.muted)
                    } else {
                        mediaMsgs.forEach { msg ->
                            val att = msg.attachment ?: return@forEach
                            val badge = when (att.type) {
                                MediaAttachmentType.IMAGE -> "🖼️ صورة"
                                MediaAttachmentType.AUDIO -> "🎙️ صوتية (${att.durationSec}ث)"
                                MediaAttachmentType.VIDEO -> "🎬 فيديو"
                                MediaAttachmentType.FILE -> "📄 ملف"
                            }
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = palette.elevated,
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Row(
                                    modifier = Modifier.padding(12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text("$badge · ${att.fileName}", style = MaterialTheme.typography.bodyMedium, color = palette.text, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        Text("${SirajMediaWireCodec.formatBytes(att.sizeBytes)} · ${msg.createdAtLabel}", style = MaterialTheme.typography.labelSmall, color = palette.muted)
                                    }
                                }
                            }
                        }
                    }
                }

                2 -> {
                    if (urls.isEmpty()) {
                        Text("لم تُرصد أي روابط https:// داخل هذه المحادثة بعد.", style = MaterialTheme.typography.bodyMedium, color = palette.muted)
                    } else {
                        urls.forEach { url ->
                            Surface(
                                onClick = {
                                    runCatching {
                                        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                                    }
                                },
                                shape = RoundedCornerShape(14.dp),
                                color = palette.elevated,
                                border = BorderStroke(1.dp, palette.border),
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Row(
                                    modifier = Modifier.padding(12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    Icon(Icons.Rounded.Link, contentDescription = null, tint = theme.accentColor(), modifier = Modifier.size(18.dp))
                                    Text(url, style = MaterialTheme.typography.bodySmall, color = theme.accentColor(), maxLines = 2, overflow = TextOverflow.Ellipsis)
                                }
                            }
                        }
                    }
                }

                else -> {
                    if (savedMsgs.isEmpty()) {
                        Text("لا توجد رسائل محفوظة أو مثبّتة بعد. اضغط مطوّلاً على أي رسالة لحفظها.", style = MaterialTheme.typography.bodyMedium, color = palette.muted)
                    } else {
                        savedMsgs.forEach { msg ->
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = palette.elevated,
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Text(RebornWireCodec.formatPreview(msg.text), style = MaterialTheme.typography.bodyMedium, color = palette.text)
                                    Text(msg.createdAtLabel, style = MaterialTheme.typography.labelSmall, color = palette.muted)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun InsightStatBox(label: String, value: String, accent: Color, modifier: Modifier = Modifier) {
    val palette = LocalSirajPalette.current
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = palette.elevated,
        border = BorderStroke(1.dp, accent.copy(alpha = 0.35f)),
        modifier = modifier,
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Text(value, style = MaterialTheme.typography.titleLarge, color = accent, fontWeight = FontWeight.Bold)
            Text(label, style = MaterialTheme.typography.labelSmall, color = palette.muted)
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RebornCatchUpSummarySheet(
    chatName: String,
    messages: List<ChatMessage>,
    theme: RebornChatTheme,
    onDismiss: () -> Unit,
) {
    val palette = LocalSirajPalette.current
    val summary = remember(messages) { RebornAnalyticsEngine.buildOfflineCatchUp(messages) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = palette.surface,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 18.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.Rounded.AutoAwesome, contentDescription = null, tint = Color(0xFFF59E0B))
                Text("ملخّص المحادثة السريع — $chatName", style = MaterialTheme.typography.titleLarge, color = palette.text)
            }
            Text(
                "تحليل محلي فوري 100% دون مغادرة جهازك لآخر ${summary.messageCountAnalyzed} رسالة:",
                style = MaterialTheme.typography.bodySmall,
                color = palette.muted,
            )

            Surface(
                shape = RoundedCornerShape(16.dp),
                color = palette.elevated,
                border = BorderStroke(1.dp, theme.accentColor().copy(alpha = 0.4f)),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("أبرز النقاط الأخيرة", style = MaterialTheme.typography.titleSmall, color = theme.accentColor())
                    if (summary.bulletHighlights.isEmpty()) {
                        Text("لا توجد رسائل كافية للتلخيص بعد.", style = MaterialTheme.typography.bodySmall, color = palette.muted)
                    } else {
                        summary.bulletHighlights.forEach { bullet ->
                            Text("• $bullet", style = MaterialTheme.typography.bodyMedium, color = palette.text)
                        }
                    }
                }
            }

            if (summary.openQuestions.isNotEmpty()) {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = palette.elevated,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("أسئلة مطروحة بانتظار إجابة (${summary.openQuestions.size})", style = MaterialTheme.typography.titleSmall, color = Color(0xFFEC4899))
                        summary.openQuestions.forEach { q ->
                            Text("؟ $q", style = MaterialTheme.typography.bodySmall, color = palette.text)
                        }
                    }
                }
            }

            if (summary.extractedLinks.isNotEmpty() || summary.activePollsCount > 0) {
                Text(
                    "روابط مذكورة: ${summary.extractedLinks.size} · استطلاعات نشطة: ${summary.activePollsCount}",
                    style = MaterialTheme.typography.labelMedium,
                    color = palette.mint,
                )
            }

            Button(
                onClick = onDismiss,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text("فهمت — العودة للمحادثة")
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RebornReminderPickerSheet(
    previewText: String,
    theme: RebornChatTheme,
    onDismiss: () -> Unit,
    onPickMinutes: (Int) -> Unit,
) {
    val palette = LocalSirajPalette.current
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = palette.surface,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.Rounded.Alarm, contentDescription = null, tint = theme.accentColor())
                Text("ذكّرني بهذه الرسالة", style = MaterialTheme.typography.titleLarge, color = palette.text)
            }
            Text(
                RebornWireCodec.formatPreview(previewText),
                style = MaterialTheme.typography.bodySmall,
                color = palette.muted,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            listOf(
                15 to "بعد 15 دقيقة",
                60 to "بعد ساعة واحدة",
                180 to "بعد 3 ساعات",
                1440 to "غداً في نفس الوقت",
            ).forEach { (mins, label) ->
                Surface(
                    onClick = {
                        onPickMinutes(mins)
                        onDismiss()
                    },
                    shape = RoundedCornerShape(14.dp),
                    color = palette.elevated,
                    border = BorderStroke(1.dp, palette.border),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(label, style = MaterialTheme.typography.titleSmall, color = palette.text)
                        Text("تفعيل ⏰", style = MaterialTheme.typography.labelMedium, color = theme.accentColor(), fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}
