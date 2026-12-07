package com.app.sirajmessenger.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.PrivacyTip
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.app.sirajmessenger.SirajViewModel
import com.app.sirajmessenger.data.model.AiProviderType
import com.app.sirajmessenger.ui.components.SirajStatusBanner
import com.app.sirajmessenger.ui.components.SirajTopBar
import com.app.sirajmessenger.ui.components.StatusChip
import com.app.sirajmessenger.ui.theme.LocalSirajPalette
import kotlinx.coroutines.launch

/**
 * Milestone 13: Opt-In Isolated AI Assistant Screen (BYOK OpenAI-Compatible / Gemini / Local Ollama).
 * Strict isolation: never reads private conversations or vault messages automatically.
 */
@Composable
fun AiAssistantScreen(
    vm: SirajViewModel,
    onBack: () -> Unit,
) {
    val palette = LocalSirajPalette.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val state by vm.state.collectAsState()
    val aiMessages by vm.aiMessages.collectAsState()
    val aiBusy by vm.aiBusy.collectAsState()
    val config = state.aiConfig

    var showConfig by remember { mutableStateOf(!config.enabled) }
    var baseUrl by remember(config.baseUrl) { mutableStateOf(config.baseUrl) }
    var modelName by remember(config.modelName) { mutableStateOf(config.modelName) }
    var apiKeyInput by remember { mutableStateOf("") }
    var hasStoredKey by remember { mutableStateOf(vm.hasStoredAiKey()) }
    var promptInput by remember { mutableStateOf("") }
    var errorMsg by remember { mutableStateOf("") }

    val quickTemplates = listOf(
        "لخّص النص التالي في 3 نقاط: ",
        "صُغ رداً مهنياً ولطيفاً على: ",
        "ترجم للعربية الفصحى بدقة: ",
        "دقّق النص التالي لغوياً وإملائياً: ",
    )

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(palette.background)
            .statusBarsPadding()
            .navigationBarsPadding()
            .imePadding(),
    ) {
        SirajTopBar(
            title = "المساعد الذكي المعزول",
            onBack = onBack,
            trailing = {
                IconButton(onClick = { showConfig = !showConfig }) {
                    Icon(Icons.Rounded.Key, contentDescription = "إعدادات المزوّد", tint = palette.primary)
                }
            },
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            SirajStatusBanner(
                message = "معزول تماماً عن محادثاتك الخاصة وخزنتك — يرسل فقط ما تكتبه هنا بطلب صريح، ومفتاح API محمي في Android Keystore.",
                icon = Icons.Rounded.PrivacyTip,
            )

            if (showConfig) {
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = palette.surface,
                    border = BorderStroke(1.dp, palette.border),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text("تفعيل المساعد (اختياري)", style = MaterialTheme.typography.titleMedium, color = palette.text)
                            Switch(
                                checked = config.enabled,
                                onCheckedChange = { vm.updateAiConfig(config.copy(enabled = it)) },
                            )
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                            listOf(
                                Triple(AiProviderType.OPENAI_COMPATIBLE, "OpenAI API", "https://api.openai.com/v1" to "gpt-4o-mini"),
                                Triple(AiProviderType.GEMINI, "Gemini", "https://generativelanguage.googleapis.com/v1beta" to "gemini-2.0-flash"),
                                Triple(AiProviderType.OLLAMA_LOCAL, "Ollama محلي", "http://192.168.1.10:11434" to "llama3.2"),
                            ).forEach { (provider, label, defaults) ->
                                val selected = config.provider == provider
                                Surface(
                                    onClick = {
                                        baseUrl = defaults.first
                                        modelName = defaults.second
                                        vm.updateAiConfig(config.copy(provider = provider, baseUrl = defaults.first, modelName = defaults.second))
                                    },
                                    shape = RoundedCornerShape(10.dp),
                                    color = if (selected) palette.primary else palette.elevated,
                                    modifier = Modifier.weight(1f),
                                ) {
                                    Text(
                                        label,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (selected) palette.primaryInk else palette.text,
                                        modifier = Modifier.padding(vertical = 8.dp, horizontal = 6.dp),
                                    )
                                }
                            }
                        }
                        OutlinedTextField(
                            value = baseUrl,
                            onValueChange = { baseUrl = it },
                            label = { Text("عنوان الخادم (Base URL)") },
                            singleLine = true,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth(),
                        )
                        OutlinedTextField(
                            value = modelName,
                            onValueChange = { modelName = it },
                            label = { Text("اسم النموذج (Model)") },
                            singleLine = true,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth(),
                        )
                        if (config.provider != AiProviderType.OLLAMA_LOCAL) {
                            OutlinedTextField(
                                value = apiKeyInput,
                                onValueChange = { apiKeyInput = it },
                                label = { Text(if (hasStoredKey) "مفتاح API محفوظ (أدخل جديداً للاستبدال)" else "مفتاح API (Keystore)") },
                                visualTransformation = PasswordVisualTransformation(),
                                singleLine = true,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(
                                onClick = {
                                    vm.updateAiConfig(
                                        config.copy(
                                            enabled = true,
                                            baseUrl = baseUrl.trim(),
                                            modelName = modelName.trim(),
                                        ),
                                        newApiKey = apiKeyInput.takeIf { it.isNotBlank() },
                                    )
                                    if (apiKeyInput.isNotBlank()) hasStoredKey = true
                                    apiKeyInput = ""
                                    showConfig = false
                                    errorMsg = ""
                                },
                                shape = RoundedCornerShape(12.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = palette.primary, contentColor = palette.primaryInk),
                                modifier = Modifier.weight(1f),
                            ) {
                                Text("حفظ الإعدادات")
                            }
                            if (hasStoredKey) {
                                OutlinedButton(
                                    onClick = {
                                        vm.clearAiKey()
                                        hasStoredKey = false
                                    },
                                    shape = RoundedCornerShape(12.dp),
                                ) {
                                    Text("مسح المفتاح", color = palette.danger)
                                }
                            }
                        }
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                StatusChip(
                    text = if (config.enabled) "${config.provider.name} · ${config.modelName}" else "المساعد متوقف",
                    mint = config.enabled,
                )
                if (aiMessages.isNotEmpty()) {
                    IconButton(onClick = { vm.clearAiSession() }, modifier = Modifier.size(32.dp)) {
                        Icon(Icons.Rounded.DeleteOutline, contentDescription = "مسح الجلسة", tint = palette.muted)
                    }
                }
            }

            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                items(quickTemplates) { tpl ->
                    Surface(
                        onClick = { promptInput = tpl },
                        shape = RoundedCornerShape(10.dp),
                        color = palette.elevated,
                        border = BorderStroke(1.dp, palette.border),
                    ) {
                        Text(
                            tpl.substringBefore(":"),
                            style = MaterialTheme.typography.labelSmall,
                            color = palette.primary,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        )
                    }
                }
            }

            if (errorMsg.isNotBlank()) {
                Text(errorMsg, color = palette.danger, style = MaterialTheme.typography.bodySmall)
            }

            LazyColumn(
                modifier = Modifier.weight(1f),
                contentPadding = PaddingValues(vertical = 6.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                if (aiMessages.isEmpty()) {
                    item {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 32.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Icon(Icons.Rounded.AutoAwesome, contentDescription = null, tint = palette.primary, modifier = Modifier.size(36.dp))
                                Text("مساعدك الكتابي الخاص", style = MaterialTheme.typography.titleMedium, color = palette.text)
                                Text(
                                    "الصق أي نص لتلخيصه أو ترجمته أو صياغته بأمان معزول تماماً.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = palette.muted,
                                )
                            }
                        }
                    }
                } else {
                    items(aiMessages, key = { it.id }) { m ->
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = if (m.fromUser) palette.myBubble else palette.surface,
                            border = BorderStroke(1.dp, palette.border),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Text(
                                        if (m.fromUser) "أنت" else "المساعد (${config.modelName})",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (m.fromUser) palette.myBubbleText.copy(alpha = 0.8f) else palette.primary,
                                    )
                                    if (!m.fromUser) {
                                        IconButton(
                                            onClick = {
                                                val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                                cm.setPrimaryClip(ClipData.newPlainText("Siraj AI", m.text))
                                            },
                                            modifier = Modifier.size(28.dp),
                                        ) {
                                            Icon(Icons.Rounded.ContentCopy, contentDescription = "نسخ", tint = palette.muted, modifier = Modifier.size(16.dp))
                                        }
                                    }
                                }
                                Text(
                                    m.text,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = if (m.fromUser) palette.myBubbleText else palette.text,
                                )
                            }
                        }
                    }
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                OutlinedTextField(
                    value = promptInput,
                    onValueChange = { promptInput = it },
                    placeholder = { Text("اكتب طلبك الصريح للمساعد…") },
                    maxLines = 4,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.weight(1f),
                )
                Surface(
                    onClick = {
                        if (!aiBusy && promptInput.isNotBlank()) {
                            val currentPrompt = promptInput
                            promptInput = ""
                            errorMsg = ""
                            scope.launch {
                                vm.sendAiPrompt(currentPrompt).onFailure { err ->
                                    errorMsg = err.message ?: "تعذر الاتصال بمزوّد الذكاء الاصطناعي."
                                }
                            }
                        }
                    },
                    shape = RoundedCornerShape(15.dp),
                    color = palette.primary,
                    modifier = Modifier.size(48.dp),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        if (aiBusy) {
                            CircularProgressIndicator(color = palette.primaryInk, strokeWidth = 2.dp, modifier = Modifier.size(20.dp))
                        } else {
                            Icon(Icons.AutoMirrored.Rounded.Send, contentDescription = "إرسال", tint = palette.primaryInk)
                        }
                    }
                }
            }
        }
    }
}
