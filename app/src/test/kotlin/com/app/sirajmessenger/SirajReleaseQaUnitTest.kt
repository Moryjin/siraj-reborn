package com.app.sirajmessenger

import com.app.sirajmessenger.data.local.BackupParseResult
import com.app.sirajmessenger.data.local.LocalBackupEngine
import com.app.sirajmessenger.data.model.AiAssistantConfig
import com.app.sirajmessenger.data.model.AiProviderType
import com.app.sirajmessenger.data.model.CallLogEntry
import com.app.sirajmessenger.data.model.CallType
import com.app.sirajmessenger.data.model.ChatMessage
import com.app.sirajmessenger.data.model.ChatThread
import com.app.sirajmessenger.data.model.CommunityPost
import com.app.sirajmessenger.data.model.GroupMember
import com.app.sirajmessenger.data.model.GroupRole
import com.app.sirajmessenger.data.model.MediaAttachment
import com.app.sirajmessenger.data.model.MediaAttachmentType
import com.app.sirajmessenger.data.model.PostAudience
import com.app.sirajmessenger.data.model.PostComment
import com.app.sirajmessenger.data.model.SirajGroupInfo
import com.app.sirajmessenger.data.model.SirajState
import com.app.sirajmessenger.data.model.SocialStory
import com.app.sirajmessenger.data.model.UserProfile
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Milestone 15: End-to-End QA verification of v6.0 state serialization,
 * encrypted backup round-trips across all M2-M13 domains (Groups, Media, Social, Stories, Calls, AI).
 */
class SirajReleaseQaUnitTest {

    @Test
    fun encryptedBackupPreservesFullV6StateAcrossAllMilestones() {
        val fullState = SirajState(
            profile = UserProfile(name = "سراج برو", sirajId = "siraj.pro", email = "pro@siraj.ly", onboarded = true),
            chats = listOf(
                ChatThread(
                    id = "grp-01",
                    name = "فريق سراج",
                    handle = "#GRP-112233",
                    isGroup = true,
                    groupInfo = SirajGroupInfo(
                        groupId = "grp-01",
                        title = "فريق سراج",
                        inviteCode = "GRP-112233",
                        isPublic = true,
                        pinnedAnnouncement = "أهلاً بالإصدار 6.0",
                        myRole = GroupRole.OWNER,
                        members = listOf(GroupMember("@siraj.pro", "سراج برو", GroupRole.OWNER)),
                    ),
                    messages = listOf(
                        ChatMessage(
                            id = "m-att-1",
                            fromMe = true,
                            text = "صورة الإصدار",
                            createdAtLabel = "12:00",
                            attachment = MediaAttachment(
                                type = MediaAttachmentType.IMAGE,
                                fileName = "release.jpg",
                                mimeType = "image/jpeg",
                                sizeBytes = 42_000L,
                            ),
                        ),
                    ),
                ),
            ),
            posts = listOf(
                CommunityPost(
                    id = "p-1",
                    authorName = "سراج برو",
                    authorHandle = "@siraj.pro",
                    text = "إطلاق النسخة السادسة!",
                    audience = PostAudience.FOLLOWERS,
                    comments = listOf(PostComment("c-1", "سارة", "@sara", "مبروك!")),
                ),
            ),
            stories = listOf(
                SocialStory(id = "st-1", authorName = "سراج برو", authorHandle = "@siraj.pro", text = "لحظة إطلاق v6.0"),
            ),
            followingHandles = listOf("@sara"),
            callHistory = listOf(
                CallLogEntry("cl-1", "سارة", "@sara", "conv-1", CallType.VIDEO, outgoing = true, durationSec = 95),
            ),
            aiConfig = AiAssistantConfig(enabled = true, provider = AiProviderType.OLLAMA_LOCAL, baseUrl = "http://192.168.1.5:11434", modelName = "llama3.2"),
        )

        val encrypted = LocalBackupEngine.exportEncryptedJson(fullState, passphrase = "SirajV6StrongPassword!")
        val restored = LocalBackupEngine.importJson(encrypted, passphrase = "SirajV6StrongPassword!")
        assertTrue(restored is BackupParseResult.Success)
        val ok = (restored as BackupParseResult.Success).state

        assertEquals("GRP-112233", ok.chats.first().groupInfo?.inviteCode)
        assertEquals(MediaAttachmentType.IMAGE, ok.chats.first().messages.first().attachment?.type)
        assertEquals(PostAudience.FOLLOWERS, ok.posts.first().audience)
        assertEquals(1, ok.posts.first().comments.size)
        assertEquals("لحظة إطلاق v6.0", ok.stories.first().text)
        assertEquals(95, ok.callHistory.first().durationSec)
        assertEquals(AiProviderType.OLLAMA_LOCAL, ok.aiConfig.provider)
    }
}
