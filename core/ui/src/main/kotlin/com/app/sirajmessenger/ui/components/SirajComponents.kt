package com.app.sirajmessenger.ui.components

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AutoStories
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Forum
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material.icons.rounded.WifiTethering
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.app.sirajmessenger.core.ui.R
import com.app.sirajmessenger.data.qr.QrCodeUtils
import com.app.sirajmessenger.ui.theme.LocalSirajPalette
import com.app.sirajmessenger.ui.theme.LocalSirajStrings
import com.app.sirajmessenger.ui.theme.ReadexProFamily

@Composable
fun SirajTopBar(
    title: String,
    onBack: (() -> Unit)? = null,
    trailing: (@Composable () -> Unit)? = null,
) {
    val palette = LocalSirajPalette.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        if (onBack != null) {
            SirajIconTile(icon = Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "رجوع", onClick = onBack)
        } else {
            Spacer(modifier = Modifier.size(48.dp))
        }
        Text(
            text = title,
            style = MaterialTheme.typography.titleLarge,
            color = palette.text,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        if (trailing != null) {
            trailing()
        } else {
            Spacer(modifier = Modifier.size(48.dp))
        }
    }
}

@Composable
fun SirajLiquidBackdrop(modifier: Modifier = Modifier) {
    val palette = LocalSirajPalette.current
    Canvas(
        modifier = modifier
            .fillMaxSize()
            .background(palette.background),
    ) {
        if (!palette.isLiquidGlass) return@Canvas
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(palette.ambientOrbPrimary, Color.Transparent),
                center = Offset(size.width * 0.16f, size.height * 0.10f),
                radius = size.minDimension * 0.72f,
            ),
            radius = size.minDimension * 0.72f,
            center = Offset(size.width * 0.16f, size.height * 0.10f),
        )
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(palette.ambientOrbSecondary, Color.Transparent),
                center = Offset(size.width * 0.86f, size.height * 0.76f),
                radius = size.minDimension * 0.78f,
            ),
            radius = size.minDimension * 0.78f,
            center = Offset(size.width * 0.86f, size.height * 0.76f),
        )
    }
}

@Composable
fun SirajIconTile(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    tint: Color? = null,
) {
    val palette = LocalSirajPalette.current
    val haptic = LocalHapticFeedback.current
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.92f else 1f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioNoBouncy,
            stiffness = Spring.StiffnessMedium,
        ),
        label = "iconTileScale",
    )
    val rim = if (palette.isLiquidGlass) {
        BorderStroke(1.dp, Brush.verticalGradient(listOf(palette.glassRimTop, palette.glassRimBottom)))
    } else {
        BorderStroke(1.dp, palette.border)
    }
    Surface(
        onClick = {
            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            onClick()
        },
        interactionSource = interactionSource,
        shape = RoundedCornerShape(14.dp),
        color = palette.surface,
        border = rim,
        modifier = Modifier
            .size(48.dp)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .semantics { this.contentDescription = contentDescription },
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = tint ?: palette.text,
                modifier = Modifier.size(20.dp),
            )
        }
    }
}

@Composable
fun SirajStatusBanner(
    message: String,
    isError: Boolean = false,
    icon: ImageVector = Icons.Rounded.Info,
) {
    val palette = LocalSirajPalette.current
    val bg = if (isError) palette.dangerSoft else palette.mintSoft
    val fg = if (isError) palette.danger else palette.mint
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = bg,
        border = BorderStroke(1.dp, fg.copy(alpha = 0.35f)),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Icon(icon, contentDescription = null, tint = fg, modifier = Modifier.size(18.dp))
            Text(
                text = message,
                style = MaterialTheme.typography.bodySmall,
                color = fg,
                modifier = Modifier.weight(1f),
            )
        }
    }
}

@Composable
fun LanternBrandEmblem(size: Dp = 64.dp) {
    val palette = LocalSirajPalette.current
    Box(
        modifier = Modifier
            .size(size)
            .clip(RoundedCornerShape(size * 0.28f))
            .background(palette.primarySoft)
            .border(1.5.dp, palette.primary.copy(alpha = 0.45f), RoundedCornerShape(size * 0.28f)),
        contentAlignment = Alignment.Center,
    ) {
        Image(
            painter = painterResource(id = R.drawable.siraj_brand_icon),
            contentDescription = "شعار سراج",
            modifier = Modifier
                .size(size - 6.dp)
                .clip(RoundedCornerShape(size * 0.22f)),
        )
    }
}

@Composable
fun AvatarBadge(
    name: String,
    colorHex: Long,
    size: Dp = 48.dp,
) {
    val letter = name.trim().firstOrNull()?.uppercaseChar()?.toString() ?: "س"
    Box(
        modifier = Modifier
            .size(size)
            .clip(RoundedCornerShape(size * 0.35f))
            .background(Color(colorHex))
            .border(1.dp, Color.White.copy(alpha = 0.22f), RoundedCornerShape(size * 0.35f)),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = letter,
            color = Color.White,
            fontFamily = ReadexProFamily,
            fontWeight = FontWeight.Bold,
            fontSize = (size.value * 0.38f).sp,
        )
    }
}

@Composable
fun StatusChip(
    text: String,
    mint: Boolean = false,
) {
    val palette = LocalSirajPalette.current
    val bg = if (mint) palette.mintSoft else palette.primarySoft
    val fg = if (mint) palette.mint else palette.primary
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(99.dp))
            .background(bg)
            .padding(horizontal = 11.dp, vertical = 4.dp),
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall,
            color = fg,
        )
    }
}

@Composable
fun LanternEmptyCard(
    icon: ImageVector,
    title: String,
    description: String,
    actions: (@Composable ColumnScope.() -> Unit)? = null,
) {
    val palette = LocalSirajPalette.current
    Surface(
        shape = RoundedCornerShape(24.dp),
        color = palette.surface,
        border = BorderStroke(1.dp, palette.border),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Box(
                modifier = Modifier
                    .size(56.dp)
                    .clip(RoundedCornerShape(18.dp))
                    .background(palette.primarySoft),
                contentAlignment = Alignment.Center,
            ) {
                Icon(icon, contentDescription = null, tint = palette.primary, modifier = Modifier.size(28.dp))
            }
            Spacer(Modifier.height(14.dp))
            Text(
                text = title,
                style = MaterialTheme.typography.titleLarge,
                color = palette.text,
                textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(6.dp))
            Text(
                text = description,
                style = MaterialTheme.typography.bodyMedium,
                color = palette.muted,
                textAlign = TextAlign.Center,
            )
            if (actions != null) {
                Spacer(Modifier.height(18.dp))
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(9.dp),
                    content = actions,
                )
            }
        }
    }
}

@Composable
fun SirajQrShareCard(
    value: String,
    title: String,
    subtitle: String,
    shareMessage: String,
    qrSize: Dp = 172.dp,
) {
    val palette = LocalSirajPalette.current
    val context = LocalContext.current
    val matrix = remember(value) { QrCodeUtils.generateMatrix(value) }
    var copied by remember { mutableStateOf(false) }

    Surface(
        shape = RoundedCornerShape(22.dp),
        color = palette.surface,
        border = BorderStroke(1.dp, palette.border),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(18.dp))
                    .background(Color.White)
                    .padding(12.dp),
            ) {
                Canvas(modifier = Modifier.size(qrSize)) {
                    if (matrix.isEmpty()) return@Canvas
                    val rows = matrix.size
                    val cell = size.width / rows.toFloat()
                    for (y in 0 until rows) {
                        val row = matrix[y]
                        for (x in row.indices) {
                            if (row[x]) {
                                drawRect(
                                    color = Color(0xFF0C1020),
                                    topLeft = Offset(x * cell, y * cell),
                                    size = Size(cell + 0.5f, cell + 0.5f),
                                )
                            }
                        }
                    }
                }
            }
            Spacer(Modifier.height(12.dp))
            Text(title, style = MaterialTheme.typography.titleMedium, color = palette.text)
            Spacer(Modifier.height(2.dp))
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = palette.muted)
            Spacer(Modifier.height(14.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                OutlinedButton(
                    onClick = {
                        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                        cm.setPrimaryClip(ClipData.newPlainText("Siraj Invite", value))
                        copied = true
                    },
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, palette.border),
                    modifier = Modifier.weight(1f),
                ) {
                    Icon(
                        imageVector = if (copied) Icons.Rounded.Check else Icons.Rounded.ContentCopy,
                        contentDescription = null,
                        tint = if (copied) palette.mint else palette.primary,
                        modifier = Modifier.size(16.dp),
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = if (copied) "تم النسخ" else "نسخ الرابط",
                        color = if (copied) palette.mint else palette.text,
                        style = MaterialTheme.typography.labelLarge,
                    )
                }
                Button(
                    onClick = {
                        val intent = Intent(Intent.ACTION_SEND).apply {
                            type = "text/plain"
                            putExtra(Intent.EXTRA_TEXT, shareMessage)
                        }
                        context.startActivity(Intent.createChooser(intent, "مشاركة عبر سراج"))
                    },
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = palette.primary,
                        contentColor = palette.primaryInk,
                    ),
                    modifier = Modifier.weight(1f),
                ) {
                    Icon(Icons.Rounded.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("مشاركة", style = MaterialTheme.typography.labelLarge)
                }
            }
        }
    }
}

enum class SirajBottomTab(
    val route: String,
    val label: String,
    val icon: ImageVector,
) {
    CHATS("chats", "الدردشات", Icons.Rounded.Forum),
    COMMUNITY("community", "القصص", Icons.Rounded.AutoStories),
    CALLS("calls", "المكالمات", Icons.Rounded.Videocam),
    PEOPLE("people", "الأشخاص", Icons.Rounded.Groups),
}

@Composable
fun SirajFloatingBottomBar(
    currentRoute: String?,
    unreadChatsCount: Int,
    onSelect: (SirajBottomTab) -> Unit,
) {
    val palette = LocalSirajPalette.current
    val strings = LocalSirajStrings.current
    val haptic = LocalHapticFeedback.current
    fun tabLabel(tab: SirajBottomTab): String = when (tab) {
        SirajBottomTab.CHATS -> strings.tabChats
        SirajBottomTab.COMMUNITY -> strings.tabCommunity
        SirajBottomTab.CALLS -> if (strings.tabChats == "Chats") "Calls" else "المكالمات"
        SirajBottomTab.PEOPLE -> if (strings.tabChats == "Chats") "People" else "الأشخاص"
    }
    val barRim = if (palette.isLiquidGlass) {
        BorderStroke(1.1.dp, Brush.verticalGradient(listOf(palette.glassRimTop, palette.glassRimBottom)))
    } else {
        BorderStroke(0.5.dp, palette.border)
    }
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .background(if (palette.isLiquidGlass) Color.Transparent else palette.surface)
            .navigationBarsPadding()
            .padding(
                horizontal = if (palette.isLiquidGlass) 14.dp else 0.dp,
                vertical = if (palette.isLiquidGlass) 8.dp else 0.dp,
            ),
    ) {
    Surface(
        shape = if (palette.isLiquidGlass) RoundedCornerShape(26.dp) else RoundedCornerShape(0.dp),
        color = palette.surface,
        border = barRim,
        shadowElevation = if (palette.isLiquidGlass) 10.dp else 0.dp,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.SpaceAround,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            SirajBottomTab.entries.forEach { tab ->
                val selected = currentRoute == tab.route
                val interactionSource = remember { MutableInteractionSource() }
                val pressed by interactionSource.collectIsPressedAsState()
                val bg by animateColorAsState(
                    targetValue = if (selected) palette.primarySoft else Color.Transparent,
                    animationSpec = tween(180, easing = SirajMotion.EaseOut),
                    label = "tabBg",
                )
                val fg by animateColorAsState(
                    targetValue = if (selected) palette.primary else palette.muted,
                    animationSpec = tween(180, easing = SirajMotion.EaseOut),
                    label = "tabFg",
                )
                val pressScale by animateFloatAsState(
                    targetValue = if (pressed) 0.94f else 1f,
                    animationSpec = spring(
                        dampingRatio = Spring.DampingRatioNoBouncy,
                        stiffness = Spring.StiffnessMediumLow,
                    ),
                    label = "tabPressScale",
                )
                val iconScale by animateFloatAsState(
                    targetValue = if (selected) 1.07f else 1f,
                    animationSpec = spring(
                        dampingRatio = Spring.DampingRatioNoBouncy,
                        stiffness = Spring.StiffnessMedium,
                    ),
                    label = "tabIconScale",
                )
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier
                        .weight(1f)
                        .graphicsLayer {
                            scaleX = pressScale
                            scaleY = pressScale
                        }
                        .clip(RoundedCornerShape(16.dp))
                        .background(bg)
                        .clickable(
                            interactionSource = interactionSource,
                            indication = null,
                        ) {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onSelect(tab)
                        }
                        .padding(vertical = 5.dp),
                ) {
                    Box(contentAlignment = Alignment.TopEnd) {
                        Icon(
                            imageVector = tab.icon,
                            contentDescription = tabLabel(tab),
                            tint = fg,
                            modifier = Modifier
                                .graphicsLayer {
                                    scaleX = iconScale
                                    scaleY = iconScale
                                }
                                .padding(horizontal = 10.dp, vertical = 2.dp)
                                .size(24.dp),
                        )
                        if (tab == SirajBottomTab.CHATS && unreadChatsCount > 0) {
                            Box(
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .background(Color(0xFFEF4444))
                                    .padding(horizontal = 5.dp, vertical = 1.dp),
                            ) {
                                Text(
                                    text = if (unreadChatsCount > 99) "99+" else unreadChatsCount.toString(),
                                    color = Color.White,
                                    fontSize = 9.5.sp,
                                    fontWeight = FontWeight.Bold,
                                )
                            }
                        }
                    }
                    Text(
                        text = tabLabel(tab),
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                        color = fg,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
    }
}

@Composable
fun SirajTabletNavigationRail(
    currentRoute: String?,
    unreadChatsCount: Int,
    onSelect: (SirajBottomTab) -> Unit,
) {
    val palette = LocalSirajPalette.current
    val strings = LocalSirajStrings.current
    val haptic = LocalHapticFeedback.current
    fun tabLabel(tab: SirajBottomTab): String = when (tab) {
        SirajBottomTab.CHATS -> strings.tabChats
        SirajBottomTab.COMMUNITY -> strings.tabCommunity
        SirajBottomTab.CALLS -> if (strings.tabChats == "Chats") "Calls" else "المكالمات"
        SirajBottomTab.PEOPLE -> if (strings.tabChats == "Chats") "People" else "الأشخاص"
    }
    val railRim = if (palette.isLiquidGlass) {
        BorderStroke(1.1.dp, Brush.verticalGradient(listOf(palette.glassRimTop, palette.glassRimBottom)))
    } else {
        BorderStroke(1.dp, palette.border)
    }
    Box(
        modifier = Modifier
            .fillMaxHeight()
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(start = 12.dp, top = 12.dp, bottom = 12.dp),
    ) {
        Surface(
            shape = RoundedCornerShape(26.dp),
            color = palette.surface,
            border = railRim,
            shadowElevation = if (palette.isLiquidGlass) 10.dp else 4.dp,
            modifier = Modifier
                .width(86.dp)
                .fillMaxHeight(),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(vertical = 14.dp, horizontal = 8.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                LanternBrandEmblem(size = 46.dp)
                Spacer(Modifier.height(6.dp))
                SirajBottomTab.entries.forEach { tab ->
                    val selected = currentRoute == tab.route
                    val interactionSource = remember { MutableInteractionSource() }
                    val pressed by interactionSource.collectIsPressedAsState()
                    val bg by animateColorAsState(
                        targetValue = if (selected) palette.primarySoft else Color.Transparent,
                        animationSpec = tween(180, easing = SirajMotion.EaseOut),
                        label = "railBg",
                    )
                    val fg by animateColorAsState(
                        targetValue = if (selected) palette.primary else palette.muted,
                        animationSpec = tween(180, easing = SirajMotion.EaseOut),
                        label = "railFg",
                    )
                    val scale by animateFloatAsState(
                        targetValue = if (pressed) 0.93f else 1f,
                        animationSpec = spring(
                            dampingRatio = Spring.DampingRatioNoBouncy,
                            stiffness = Spring.StiffnessMediumLow,
                        ),
                        label = "railScale",
                    )
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier
                            .fillMaxWidth()
                            .graphicsLayer {
                                scaleX = scale
                                scaleY = scale
                            }
                            .clip(RoundedCornerShape(18.dp))
                            .background(bg)
                            .clickable(
                                interactionSource = interactionSource,
                                indication = null,
                            ) {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onSelect(tab)
                            }
                            .padding(vertical = 10.dp),
                    ) {
                        Box(contentAlignment = Alignment.TopEnd) {
                            Icon(
                                imageVector = tab.icon,
                                contentDescription = tabLabel(tab),
                                tint = fg,
                                modifier = Modifier
                                    .padding(horizontal = 6.dp, vertical = 2.dp)
                                    .size(22.dp),
                            )
                            if (tab == SirajBottomTab.CHATS && unreadChatsCount > 0) {
                                Box(
                                    modifier = Modifier
                                        .clip(CircleShape)
                                        .background(Color(0xFFEF4444))
                                        .padding(horizontal = 4.dp, vertical = 1.dp),
                                ) {
                                    Text(
                                        text = if (unreadChatsCount > 99) "99+" else unreadChatsCount.toString(),
                                        color = Color.White,
                                        fontSize = 8.5.sp,
                                        fontWeight = FontWeight.Bold,
                                    )
                                }
                            }
                        }
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = tabLabel(tab),
                            style = MaterialTheme.typography.labelSmall,
                            color = fg,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
        }
    }
}
