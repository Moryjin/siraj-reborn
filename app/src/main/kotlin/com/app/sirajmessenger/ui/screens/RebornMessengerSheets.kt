package com.app.sirajmessenger.ui.screens

import android.content.Intent
import android.os.Build
import android.provider.Settings
import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.BubbleChart
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Poll
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.app.sirajmessenger.data.model.ChatThread
import com.app.sirajmessenger.data.model.RebornBubbleNote
import com.app.sirajmessenger.data.model.RebornChatCustomization
import com.app.sirajmessenger.data.model.RebornChatTheme
import com.app.sirajmessenger.ui.components.accentColor
import com.app.sirajmessenger.ui.components.gradientBrush
import com.app.sirajmessenger.ui.theme.LocalSirajPalette

private val MOOD_EMOJIS = listOf("⚡", "☕", "🎧", "💻", "🔥", "🌙", "🎮", "✨")
private val QUICK_EMOJI_CHOICES = listOf("👍", "❤️", "🔥", "😂", "⚡", "🎉", "👑", "🤝")

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RebornBubbleNoteComposerSheet(
    existingNote: RebornBubbleNote?,
    onDismiss: () -> Unit,
    onSave: (String, String) -> Unit,
    onClear: () -> Unit,
) {
    val palette = LocalSirajPalette.current
    var noteText by remember(existingNote) { mutableStateOf(existingNote?.text.orEmpty()) }
    var mood by remember(existingNote) { mutableStateOf(existingNote?.moodEmoji ?: "⚡") }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = palette.surface,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text("ملاحظتك الفقاعية (24 ساعة)", style = MaterialTheme.typography.titleLarge, color = palette.text)
            Text(
                "تظهر أعلى صورتك في شريط النشطين مثل فيسبوك مسنجر وتختفي تلقائياً بعد 24 ساعة.",
                style = MaterialTheme.typography.bodySmall,
                color = palette.muted,
            )

            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(MOOD_EMOJIS) { emoji ->
                    val selected = mood == emoji
                    Surface(
                        onClick = { mood = emoji },
                        shape = CircleShape,
                        color = if (selected) palette.primarySoft else palette.elevated,
                        border = BorderStroke(1.5.dp, if (selected) palette.primary else palette.border),
                        modifier = Modifier.size(44.dp),
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text(emoji, fontSize = 20.sp)
                        }
                    }
                }
            }

            OutlinedTextField(
                value = noteText,
                onValueChange = { if (it.length <= 80) noteText = it },
                label = { Text("بماذا تفكر الآن؟") },
                placeholder = { Text("مثال: أبرمج ميزة جديدة ⚡") },
                singleLine = true,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth(),
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                if (existingNote != null) {
                    TextButton(
                        onClick = {
                            onClear()
                            onDismiss()
                        },
                    ) {
                        Icon(Icons.Rounded.Delete, contentDescription = null, tint = palette.danger, modifier = Modifier.size(18.dp))
                        Text(" مسح الملاحظة", color = palette.danger)
                    }
                }
                Spacer(Modifier.weight(1f))
                Button(
                    onClick = {
                        if (noteText.isNotBlank()) {
                            onSave(noteText, mood)
                            onDismiss()
                        }
                    },
                    enabled = noteText.isNotBlank(),
                    shape = RoundedCornerShape(14.dp),
                ) {
                    Text("نشر الملاحظة")
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RebornPollComposerSheet(
    onDismiss: () -> Unit,
    onCreatePoll: (String, List<String>) -> Unit,
) {
    val palette = LocalSirajPalette.current
    var question by remember { mutableStateOf("") }
    var opt1 by remember { mutableStateOf("") }
    var opt2 by remember { mutableStateOf("") }
    var opt3 by remember { mutableStateOf("") }
    var opt4 by remember { mutableStateOf("") }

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
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.Rounded.Poll, contentDescription = null, tint = palette.primary)
                Text("إنشاء استطلاع رأي تفاعلي", style = MaterialTheme.typography.titleLarge, color = palette.text)
            }
            Text(
                "يظهر كبطاقة تفاعلية في سراج ريبورن وكنص عربي مقروء في سراج v6.",
                style = MaterialTheme.typography.bodySmall,
                color = palette.muted,
            )

            OutlinedTextField(
                value = question,
                onValueChange = { question = it },
                label = { Text("سؤال الاستطلاع") },
                placeholder = { Text("مثال: ما أفضل موعد لاجتماع اليوم؟") },
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth(),
            )
            OutlinedTextField(
                value = opt1,
                onValueChange = { opt1 = it },
                label = { Text("الخيار الأول *") },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth(),
            )
            OutlinedTextField(
                value = opt2,
                onValueChange = { opt2 = it },
                label = { Text("الخيار الثاني *") },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth(),
            )
            OutlinedTextField(
                value = opt3,
                onValueChange = { opt3 = it },
                label = { Text("الخيار الثالث (اختياري)") },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth(),
            )
            OutlinedTextField(
                value = opt4,
                onValueChange = { opt4 = it },
                label = { Text("الخيار الرابع (اختياري)") },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth(),
            )

            val validOptions = listOf(opt1, opt2, opt3, opt4).map { it.trim() }.filter { it.isNotBlank() }
            Button(
                onClick = {
                    if (question.isNotBlank() && validOptions.size >= 2) {
                        onCreatePoll(question.trim(), validOptions)
                        onDismiss()
                    }
                },
                enabled = question.isNotBlank() && validOptions.size >= 2,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text("إرسال الاستطلاع الآن")
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RebornChatCustomizationSheet(
    chat: ChatThread,
    customization: RebornChatCustomization,
    onDismiss: () -> Unit,
    onSelectTheme: (RebornChatTheme) -> Unit,
    onSaveNickname: (String) -> Unit,
    onSelectQuickEmoji: (String) -> Unit,
    onToggleVanishMode: () -> Unit,
    onOpenChatBubble: () -> Boolean,
    onTestScreenshotRoast: () -> Unit,
) {
    val palette = LocalSirajPalette.current
    val context = LocalContext.current
    var nicknameInput by remember(customization.nickname) { mutableStateOf(customization.nickname) }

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
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.Rounded.Palette, contentDescription = null, tint = customization.theme.accentColor())
                Text("تخصيص المحادثة — سراج ريبورن", style = MaterialTheme.typography.titleLarge, color = palette.text)
            }

            // 1. 8-Theme Per-Chat Gradient Picker
            Text("ثيم الدردشة (8 تدرّجات حية)", style = MaterialTheme.typography.titleMedium, color = palette.text)
            LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                items(RebornChatTheme.entries) { theme ->
                    val selected = customization.theme == theme
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier.clickable { onSelectTheme(theme) },
                    ) {
                        Box(
                            modifier = Modifier
                                .size(50.dp)
                                .clip(CircleShape)
                                .background(theme.gradientBrush())
                                .border(
                                    width = if (selected) 3.dp else 1.dp,
                                    color = if (selected) palette.text else palette.border,
                                    shape = CircleShape,
                                ),
                            contentAlignment = Alignment.Center,
                        ) {
                            if (selected) {
                                Icon(Icons.Rounded.Check, contentDescription = null, tint = Color.White, modifier = Modifier.size(22.dp))
                            }
                        }
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = theme.labelAr,
                            style = MaterialTheme.typography.labelSmall,
                            color = if (selected) palette.text else palette.muted,
                        )
                    }
                }
            }

            HorizontalDivider(color = palette.border)

            // 2. Custom Quick Reaction Emoji
            Text("زر التفاعل السريع (ضغط = إرسال · مطوّل = ضخم)", style = MaterialTheme.typography.titleMedium, color = palette.text)
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(QUICK_EMOJI_CHOICES) { emoji ->
                    val selected = customization.quickReactionEmoji == emoji
                    Surface(
                        onClick = { onSelectQuickEmoji(emoji) },
                        shape = CircleShape,
                        color = if (selected) customization.theme.accentColor().copy(alpha = 0.2f) else palette.elevated,
                        border = BorderStroke(1.5.dp, if (selected) customization.theme.accentColor() else palette.border),
                        modifier = Modifier.size(44.dp),
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text(emoji, fontSize = 20.sp)
                        }
                    }
                }
            }

            HorizontalDivider(color = palette.border)

            // 3. Peer Nickname
            Text("لقب مخصص لـ ${chat.name}", style = MaterialTheme.typography.titleMedium, color = palette.text)
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                OutlinedTextField(
                    value = nicknameInput,
                    onValueChange = { if (it.length <= 48) nicknameInput = it },
                    placeholder = { Text("اتركه فارغاً للاسم الأصلي") },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.weight(1f),
                )
                Button(
                    onClick = {
                        onSaveNickname(nicknameInput)
                        Toast.makeText(context, "تم حفظ اللقب بنجاح", Toast.LENGTH_SHORT).show()
                    },
                    shape = RoundedCornerShape(14.dp),
                ) {
                    Text("حفظ")
                }
            }

            HorizontalDivider(color = palette.border)

            // 4. Vanish Mode disabled notice (C-07: no server/peer deletion implemented yet)
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = if (customization.vanishModeEnabled) Color(0xFF1A1030) else palette.elevated,
                border = BorderStroke(1.dp, if (customization.vanishModeEnabled) Color(0xFFF59E0B) else palette.border),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    modifier = Modifier.padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.VisibilityOff,
                        contentDescription = null,
                        tint = if (customization.vanishModeEnabled) Color(0xFFF59E0B) else palette.muted,
                        modifier = Modifier.size(24.dp),
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (customization.vanishModeEnabled) {
                                "إخفاء محلي قديم مفعّل (ليس حذفاً)"
                            } else {
                                "الرسائل المؤقتة (معطّلة حالياً)"
                            },
                            style = MaterialTheme.typography.titleMedium,
                            color = palette.text,
                        )
                        Text(
                            text = if (customization.vanishModeEnabled) {
                                "تحذير: هذا الوضع يخفي الرسائل على جهازك فقط ولا يحذفها من الخادم أو من جهاز الطرف الآخر. أغلقه الآن."
                            } else {
                                "غير متاح مؤقتاً لضمان الحذف الحقيقي من الخادم وجهاز الطرف الآخر قبل تفعيله."
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = palette.muted,
                        )
                    }
                    Switch(
                        checked = customization.vanishModeEnabled,
                        enabled = customization.vanishModeEnabled,
                        onCheckedChange = { if (customization.vanishModeEnabled) onToggleVanishMode() },
                    )
                }
            }

            // 5. Floating Chat Head / Android Bubble Launcher + Roast Preview
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Button(
                    onClick = {
                        val launched = onOpenChatBubble()
                        if (launched) {
                            Toast.makeText(context, "تم فتح فقاعة المحادثة العائمة", Toast.LENGTH_SHORT).show()
                            onDismiss()
                        } else {
                            Toast.makeText(context, "فعّل إذن الفقاعات للتطبيق من شاشة الإعدادات", Toast.LENGTH_LONG).show()
                            val settingsIntent = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                                Intent(Settings.ACTION_APP_NOTIFICATION_BUBBLE_SETTINGS).apply {
                                    putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
                                }
                            } else {
                                Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).apply {
                                    putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
                                }
                            }
                            runCatching { context.startActivity(settingsIntent) }
                        }
                    },
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = customization.theme.accentColor()),
                    modifier = Modifier.weight(1f),
                ) {
                    Icon(Icons.Rounded.BubbleChart, contentDescription = null, modifier = Modifier.size(18.dp))
                    Text(" فتح كفقاعة عائمة", fontWeight = FontWeight.Bold)
                }
                Surface(
                    onClick = {
                        onDismiss()
                        onTestScreenshotRoast()
                    },
                    shape = RoundedCornerShape(14.dp),
                    color = palette.elevated,
                    border = BorderStroke(1.dp, palette.border),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Icon(Icons.Rounded.AutoAwesome, contentDescription = null, tint = Color(0xFFF59E0B), modifier = Modifier.size(16.dp))
                        Text("درع السكرين", style = MaterialTheme.typography.labelMedium, color = palette.text)
                    }
                }
            }
        }
    }
}
