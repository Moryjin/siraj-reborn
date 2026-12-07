package com.app.sirajmessenger.ui.components

import android.content.Intent
import android.net.Uri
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.LooksOne
import androidx.compose.material.icons.rounded.Map
import androidx.compose.material.icons.rounded.PersonAdd
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.app.sirajmessenger.data.model.RebornChatTheme
import com.app.sirajmessenger.ui.theme.LocalSirajPalette
import java.util.Locale

@Composable
fun RebornViewOnceCard(
    messageId: String,
    secretText: String,
    fromMe: Boolean,
    consumed: Boolean,
    theme: RebornChatTheme,
    onConsume: (String) -> Unit,
) {
    val palette = LocalSirajPalette.current
    var showSecretDialog by remember(messageId) { mutableStateOf(false) }

    Surface(
        onClick = { if (!consumed) showSecretDialog = true },
        shape = RoundedCornerShape(18.dp),
        color = if (consumed) palette.elevated else if (fromMe) theme.accentColor().copy(alpha = 0.22f) else palette.surface,
        border = BorderStroke(
            width = 1.2.dp,
            color = if (consumed) palette.border else theme.accentColor(),
        ),
        modifier = Modifier.widthIn(min = 210.dp, max = 280.dp),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 11.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .clip(CircleShape)
                    .background(if (consumed) palette.border else theme.accentColor().copy(alpha = 0.22f)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = if (consumed) Icons.Rounded.CheckCircle else Icons.Rounded.LooksOne,
                    contentDescription = null,
                    tint = if (consumed) palette.muted else theme.accentColor(),
                    modifier = Modifier.size(20.dp),
                )
            }
            Column {
                Text(
                    text = if (consumed) "مخفية محلياً على هذا الجهاز" else "رسالة بإخفاء محلي (غير محذوفة)",
                    style = MaterialTheme.typography.labelLarge,
                    color = if (consumed) palette.muted else palette.text,
                )
                Text(
                    text = if (consumed) "أُخفيت محلياً فقط — تبقى محفوظة على الخادم" else "اضغط للعرض (لا تُحذف من الخادم أو الطرف الآخر)",
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.muted,
                )
            }
        }
    }

    if (showSecretDialog) {
        AlertDialog(
            onDismissRequest = {
                showSecretDialog = false
                onConsume(messageId)
            },
            containerColor = palette.surface,
            title = {
                Text("رسالة بإخفاء محلي فقط ⚠️", color = palette.text)
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = palette.elevated,
                        border = BorderStroke(1.dp, theme.accentColor().copy(alpha = 0.5f)),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(
                            text = secretText,
                            style = MaterialTheme.typography.bodyLarge,
                            color = palette.text,
                            modifier = Modifier.padding(14.dp),
                        )
                    }
                    Text(
                        text = "تنبيه: الإغلاق يخفي العرض على هذا الجهاز فقط، ولا يحذف النص من الخادم ولا من جهاز الطرف الآخر.",
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.muted,
                    )
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showSecretDialog = false
                        onConsume(messageId)
                    },
                ) {
                    Text("إغلاق وإخفاء محلياً", color = theme.accentColor(), fontWeight = FontWeight.Bold)
                }
            },
        )
    }
}

@Composable
fun RebornStickerCard(
    glyph: String,
    title: String,
    theme: RebornChatTheme,
) {
    val palette = LocalSirajPalette.current
    Surface(
        shape = RoundedCornerShape(24.dp),
        color = palette.surface,
        border = BorderStroke(1.2.dp, theme.accentColor().copy(alpha = 0.45f)),
        shadowElevation = 3.dp,
        modifier = Modifier.widthIn(min = 148.dp, max = 196.dp),
    ) {
        Column(
            modifier = Modifier
                .background(
                    Brush.verticalGradient(
                        listOf(theme.accentColor().copy(alpha = 0.14f), Color.Transparent),
                    ),
                )
                .padding(horizontal = 16.dp, vertical = 14.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Text(text = glyph, fontSize = 48.sp)
            Text(
                text = title,
                style = MaterialTheme.typography.labelLarge,
                color = palette.text,
                textAlign = TextAlign.Center,
            )
        }
    }
}

@Composable
fun RebornLocationCard(
    label: String,
    lat: Double,
    lng: Double,
    theme: RebornChatTheme,
) {
    val palette = LocalSirajPalette.current
    val context = LocalContext.current
    val coords = String.format(Locale.US, "%.4f, %.4f", lat, lng)

    Surface(
        shape = RoundedCornerShape(20.dp),
        color = palette.surface,
        border = BorderStroke(1.dp, theme.accentColor().copy(alpha = 0.48f)),
        modifier = Modifier.widthIn(min = 230.dp, max = 290.dp),
    ) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(66.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(theme.gradientBrush()),
                contentAlignment = Alignment.Center,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Icon(Icons.Rounded.LocationOn, contentDescription = null, tint = Color.White, modifier = Modifier.size(26.dp))
                    Text("موقع جغرافي مشترك", style = MaterialTheme.typography.labelLarge, color = Color.White)
                }
            }
            Text(text = label, style = MaterialTheme.typography.titleMedium, color = palette.text)
            Text(text = coords, style = MaterialTheme.typography.labelSmall, color = palette.muted)
            Button(
                onClick = {
                    val uri = Uri.parse("geo:$lat,$lng?q=$lat,$lng(${Uri.encode(label)})")
                    val intent = Intent(Intent.ACTION_VIEW, uri).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    runCatching { context.startActivity(intent) }
                },
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(containerColor = theme.accentColor()),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Icon(Icons.Rounded.Map, contentDescription = null, modifier = Modifier.size(16.dp))
                Text(" فتح في الخرائط", fontWeight = FontWeight.Bold)
            }
        }
    }
}

@Composable
fun RebornContactShareCard(
    displayName: String,
    handle: String,
    theme: RebornChatTheme,
    onStartDirectChat: (String) -> Unit,
) {
    val palette = LocalSirajPalette.current
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = palette.surface,
        border = BorderStroke(1.dp, theme.accentColor().copy(alpha = 0.48f)),
        modifier = Modifier.widthIn(min = 230.dp, max = 280.dp),
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                AvatarBadge(name = displayName, colorHex = theme.startColorHex, size = 44.dp)
                Column(modifier = Modifier.weight(1f)) {
                    Text(displayName, style = MaterialTheme.typography.titleMedium, color = palette.text)
                    Text(handle, style = MaterialTheme.typography.bodySmall, color = theme.accentColor())
                }
            }
            Button(
                onClick = { onStartDirectChat(handle) },
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(containerColor = theme.accentColor()),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Icon(Icons.Rounded.PersonAdd, contentDescription = null, modifier = Modifier.size(16.dp))
                Text(" مراسلة فورية", fontWeight = FontWeight.Bold)
            }
        }
    }
}
