package com.app.sirajmessenger.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.app.sirajmessenger.SirajViewModel
import com.app.sirajmessenger.data.model.ChatThread
import com.app.sirajmessenger.ui.components.AvatarBadge
import com.app.sirajmessenger.ui.components.LanternEmptyCard
import com.app.sirajmessenger.ui.components.SirajSearchField
import com.app.sirajmessenger.ui.components.SirajSectionHeader
import com.app.sirajmessenger.ui.components.SirajTopBar
import com.app.sirajmessenger.ui.theme.LocalSirajPalette
import com.app.sirajmessenger.ui.theme.LocalSirajStrings

data class MessageSearchMatch(
    val chat: ChatThread,
    val messageId: String,
    val snippet: String,
    val timeLabel: String,
)

internal fun searchConversationsAndMessages(
    chats: List<ChatThread>,
    rawQuery: String,
): Pair<List<ChatThread>, List<MessageSearchMatch>> {
    val q = rawQuery.trim().lowercase()
    if (q.isEmpty()) return emptyList<ChatThread>() to emptyList()
    val visible = chats.filter { !it.hidden }
    val matchingChats = visible.filter {
        it.name.lowercase().contains(q) || it.handle.lowercase().contains(q)
    }
    val matchingMessages = visible.flatMap { chat ->
        chat.messages
            .filter { it.text.lowercase().contains(q) }
            .map { msg ->
                MessageSearchMatch(
                    chat = chat,
                    messageId = msg.id,
                    snippet = msg.text,
                    timeLabel = msg.createdAtLabel,
                )
            }
    }.take(40)
    return matchingChats to matchingMessages
}

@Composable
fun GlobalSearchScreen(
    vm: SirajViewModel,
    onBack: () -> Unit,
    onOpenChat: (String) -> Unit,
) {
    val palette = LocalSirajPalette.current
    val strings = LocalSirajStrings.current
    val state by vm.state.collectAsState()
    var query by remember { mutableStateOf("") }

    val (matchingChats, matchingMessages) = remember(state.chats, query) {
        searchConversationsAndMessages(state.chats, query)
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(if (palette.isLiquidGlass) androidx.compose.ui.graphics.Color.Transparent else palette.background)
            .statusBarsPadding(),
    ) {
        SirajTopBar(title = strings.searchGlobalTitle, onBack = onBack)

        Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp)) {
            SirajSearchField(
                query = query,
                onQueryChange = { query = it },
                placeholder = strings.searchPlaceholder,
            )
        }

        if (query.trim().isEmpty()) {
            Column(modifier = Modifier.padding(20.dp)) {
                LanternEmptyCard(
                    icon = Icons.Rounded.Search,
                    title = strings.searchGlobalTitle,
                    description = strings.searchEmptyDesc,
                )
            }
        } else if (matchingChats.isEmpty() && matchingMessages.isEmpty()) {
            Column(modifier = Modifier.padding(20.dp)) {
                LanternEmptyCard(
                    icon = Icons.Rounded.Search,
                    title = strings.searchEmptyTitle,
                    description = strings.searchEmptyDesc,
                )
            }
        } else {
            LazyColumn(
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxSize(),
            ) {
                if (matchingChats.isNotEmpty()) {
                    item {
                        SirajSectionHeader(title = strings.tabChats, badge = matchingChats.size.toString())
                    }
                    items(matchingChats, key = { "chat-${it.id}" }) { chat ->
                        Surface(
                            onClick = { onOpenChat(chat.id) },
                            shape = RoundedCornerShape(18.dp),
                            color = palette.surface,
                            border = BorderStroke(1.dp, palette.border),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                AvatarBadge(name = chat.name, colorHex = chat.avatarColorHex, size = 44.dp)
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(chat.name, style = MaterialTheme.typography.titleMedium, color = palette.text)
                                    Text(chat.handle, style = MaterialTheme.typography.bodySmall, color = palette.muted)
                                }
                            }
                        }
                    }
                }

                if (matchingMessages.isNotEmpty()) {
                    item {
                        SirajSectionHeader(
                            title = if (strings.tabChats == "Chats") "Messages" else "الرسائل المطابقة",
                            badge = matchingMessages.size.toString(),
                            modifier = Modifier.padding(top = 6.dp),
                        )
                    }
                    items(matchingMessages, key = { "msg-${it.chat.id}-${it.messageId}" }) { match ->
                        Surface(
                            onClick = { onOpenChat(match.chat.id) },
                            shape = RoundedCornerShape(18.dp),
                            color = palette.surface,
                            border = BorderStroke(1.dp, palette.border),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                AvatarBadge(name = match.chat.name, colorHex = match.chat.avatarColorHex, size = 40.dp)
                                Column(modifier = Modifier.weight(1f)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                    ) {
                                        Text(match.chat.name, style = MaterialTheme.typography.titleMedium, color = palette.text)
                                        Text(match.timeLabel, style = MaterialTheme.typography.labelSmall, color = palette.muted)
                                    }
                                    Text(
                                        text = match.snippet,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = palette.muted,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
