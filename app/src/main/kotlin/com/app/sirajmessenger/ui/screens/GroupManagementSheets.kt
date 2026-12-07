package com.app.sirajmessenger.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.app.sirajmessenger.SirajViewModel
import com.app.sirajmessenger.data.model.ChatThread
import com.app.sirajmessenger.data.model.GroupRbac
import com.app.sirajmessenger.data.model.GroupRole
import com.app.sirajmessenger.data.qr.QrCodeUtils
import com.app.sirajmessenger.ui.components.SirajQrShareCard
import com.app.sirajmessenger.ui.components.StatusChip
import com.app.sirajmessenger.ui.theme.LocalSirajPalette
import kotlinx.coroutines.launch

/**
 * Milestone 9: Create Group / Join by Invite Code Bottom Sheet.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CreateOrJoinGroupSheet(
    vm: SirajViewModel,
    onDismiss: () -> Unit,
    onGroupReady: (String) -> Unit,
) {
    val palette = LocalSirajPalette.current
    val scope = rememberCoroutineScope()

    var title by remember { mutableStateOf("") }
    var desc by remember { mutableStateOf("") }
    var membersRaw by remember { mutableStateOf("") }
    var isPublic by remember { mutableStateOf(false) }
    var joinCode by remember { mutableStateOf("") }
    var error by remember { mutableStateOf("") }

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
            Text("إنشاء مجموعة أو قناة سراج", style = MaterialTheme.typography.titleLarge, color = palette.text)
            OutlinedTextField(
                value = title,
                onValueChange = { title = it; error = "" },
                label = { Text("اسم المجموعة") },
                singleLine = true,
                shape = RoundedCornerShape(13.dp),
                modifier = Modifier.fillMaxWidth(),
            )
            OutlinedTextField(
                value = desc,
                onValueChange = { desc = it },
                label = { Text("الوصف (اختياري)") },
                maxLines = 2,
                shape = RoundedCornerShape(13.dp),
                modifier = Modifier.fillMaxWidth(),
            )
            OutlinedTextField(
                value = membersRaw,
                onValueChange = { membersRaw = it },
                label = { Text("أعضاء أوليون (مثل @sara, @omar)") },
                singleLine = true,
                shape = RoundedCornerShape(13.dp),
                modifier = Modifier.fillMaxWidth(),
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("مجموعة عامة قابلة للانضمام بالرابط", style = MaterialTheme.typography.bodyMedium, color = palette.text)
                Switch(checked = isPublic, onCheckedChange = { isPublic = it })
            }
            Button(
                onClick = {
                    if (title.trim().length < 2) {
                        error = "اكتب اسماً للمجموعة (حرفين على الأقل)."
                        return@Button
                    }
                    scope.launch {
                        val handles = membersRaw.split(',', ' ', '،').filter { it.isNotBlank() }
                        val createdId = vm.createGroup(title, desc, isPublic, handles)
                        if (createdId != null) {
                            onDismiss()
                            onGroupReady(createdId)
                        }
                    }
                },
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(containerColor = palette.primary, contentColor = palette.primaryInk),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text("إنشاء المجموعة الآن")
            }

            Spacer(Modifier.height(6.dp))
            Text("أو انضم برمز دعوة (siraj://group/...)", style = MaterialTheme.typography.titleMedium, color = palette.text)
            OutlinedTextField(
                value = joinCode,
                onValueChange = { joinCode = it; error = "" },
                placeholder = { Text("GRP-XXXXXX أو رابط الدعوة") },
                singleLine = true,
                shape = RoundedCornerShape(13.dp),
                modifier = Modifier.fillMaxWidth(),
            )
            OutlinedButton(
                onClick = {
                    scope.launch {
                        val id = vm.joinGroupByInvite(joinCode)
                        if (id != null) {
                            onDismiss()
                            onGroupReady(id)
                        } else {
                            error = "رمز الدعوة غير صالح."
                        }
                    }
                },
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(1.dp, palette.border),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text("انضمام للمجموعة", color = palette.primary)
            }
            if (error.isNotBlank()) {
                Text(error, color = palette.danger, style = MaterialTheme.typography.bodySmall)
            }
        }
    }
}

/**
 * Milestone 9: Group Info, Role-Based Access Control (RBAC), Pinned Announcement & QR Invite Sheet.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GroupManagementSheet(
    vm: SirajViewModel,
    chat: ChatThread,
    onDismiss: () -> Unit,
) {
    val palette = LocalSirajPalette.current
    val info = chat.groupInfo ?: return
    var newMemberInput by remember { mutableStateOf("") }
    var announcementInput by remember(info.pinnedAnnouncement) { mutableStateOf(info.pinnedAnnouncement) }
    var feedback by remember { mutableStateOf("") }
    val inviteUri = QrCodeUtils.buildGroupInviteUri(info.inviteCode)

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
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(info.title, style = MaterialTheme.typography.titleLarge, color = palette.text)
                StatusChip(text = "دورك: ${roleArabicLabel(info.myRole)}", mint = true)
            }
            if (info.description.isNotBlank()) {
                Text(info.description, style = MaterialTheme.typography.bodySmall, color = palette.muted)
            }

            if (info.inviteCode.isNotBlank()) {
                SirajQrShareCard(
                    value = inviteUri,
                    title = "دعوة المجموعة (${info.inviteCode})",
                    subtitle = if (info.isPublic) "مجموعة عامة · شارك الرمز للانضمام" else "مجموعة خاصة · بالرمز فقط",
                    shareMessage = "انضم لمجموعة ${info.title} على سراج:\n$inviteUri",
                    qrSize = 128.dp,
                )
            }

            if (GroupRbac.canPinAnnouncement(info.myRole)) {
                Text("الإعلان المثبّت للمجموعة", style = MaterialTheme.typography.titleMedium, color = palette.text)
                OutlinedTextField(
                    value = announcementInput,
                    onValueChange = { announcementInput = it },
                    placeholder = { Text("اكتب إعلاناً يظهر لجميع الأعضاء...") },
                    maxLines = 2,
                    shape = RoundedCornerShape(13.dp),
                    modifier = Modifier.fillMaxWidth(),
                )
                Button(
                    onClick = {
                        if (vm.updateGroupAnnouncement(chat.id, announcementInput)) {
                            feedback = "تم تحديث إعلان المجموعة."
                        }
                    },
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = palette.primary, contentColor = palette.primaryInk),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text("حفظ وتثبيت الإعلان")
                }
            }

            if (GroupRbac.canManageMembers(info.myRole)) {
                Text("إضافة عضو جديد", style = MaterialTheme.typography.titleMedium, color = palette.text)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    OutlinedTextField(
                        value = newMemberInput,
                        onValueChange = { newMemberInput = it },
                        placeholder = { Text("@username") },
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.weight(1f),
                    )
                    Button(
                        onClick = {
                            if (vm.addGroupMember(chat.id, newMemberInput)) {
                                newMemberInput = ""
                                feedback = "تمت إضافة العضو."
                            } else {
                                feedback = "تحقق من المعرّف أو أن العضو موجود مسبقاً."
                            }
                        },
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = palette.mint, contentColor = palette.primaryInk),
                    ) {
                        Text("إضافة")
                    }
                }
            }

            Text("الأعضاء والصلاحيات (${info.members.size})", style = MaterialTheme.typography.titleMedium, color = palette.text)
            info.members.forEach { member ->
                Surface(
                    shape = RoundedCornerShape(13.dp),
                    color = palette.elevated,
                    border = BorderStroke(1.dp, palette.border),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(member.displayName, style = MaterialTheme.typography.labelLarge, color = palette.text)
                            Text("${member.handle} · ${roleArabicLabel(member.role)}", style = MaterialTheme.typography.labelSmall, color = palette.muted)
                        }
                        if (member.role != GroupRole.OWNER && GroupRbac.canManageMembers(info.myRole)) {
                            val nextRole = when (member.role) {
                                GroupRole.MEMBER -> GroupRole.MODERATOR
                                GroupRole.MODERATOR -> if (info.myRole == GroupRole.OWNER) GroupRole.ADMIN else GroupRole.MEMBER
                                GroupRole.ADMIN -> GroupRole.MEMBER
                                GroupRole.OWNER -> GroupRole.OWNER
                            }
                            OutlinedButton(
                                onClick = { vm.updateGroupMemberRole(chat.id, member.handle, nextRole) },
                                shape = RoundedCornerShape(10.dp),
                            ) {
                                Text("→ ${roleArabicLabel(nextRole)}", style = MaterialTheme.typography.labelSmall, color = palette.primary)
                            }
                        }
                    }
                }
            }

            if (feedback.isNotBlank()) {
                Text(feedback, color = palette.mint, style = MaterialTheme.typography.bodySmall)
            }
        }
    }
}

private fun roleArabicLabel(role: GroupRole): String = when (role) {
    GroupRole.OWNER -> "مالك"
    GroupRole.ADMIN -> "مدير"
    GroupRole.MODERATOR -> "مشرف"
    GroupRole.MEMBER -> "عضو"
}
