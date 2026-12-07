package com.app.sirajmessenger.core.database

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface SirajConversationDao {
    @Query("SELECT * FROM conversations ORDER BY updatedAtMs DESC")
    suspend fun getAll(): List<ConversationEntity>

    @Query("SELECT * FROM conversations ORDER BY updatedAtMs DESC")
    fun observeAll(): Flow<List<ConversationEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(items: List<ConversationEntity>)

    @Query("DELETE FROM conversations")
    suspend fun deleteAll()
}

@Dao
interface SirajMessageDao {
    @Query("SELECT * FROM messages WHERE conversationId = :conversationId ORDER BY createdAtMs ASC")
    suspend fun getForConversation(conversationId: String): List<MessageEntity>

    @Query("SELECT * FROM messages ORDER BY createdAtMs ASC")
    suspend fun getAll(): List<MessageEntity>

    @Query("SELECT * FROM messages WHERE text LIKE '%' || :query || '%' ORDER BY createdAtMs DESC LIMIT 50")
    suspend fun searchByBody(query: String): List<MessageEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(items: List<MessageEntity>)

    @Query("DELETE FROM messages WHERE expiresAtMs IS NOT NULL AND expiresAtMs <= :nowMs")
    suspend fun deleteExpired(nowMs: Long)

    @Query("DELETE FROM messages")
    suspend fun deleteAll()
}

@Dao
interface SirajOutboxDao {
    @Query("SELECT * FROM outbox_queue ORDER BY createdAtMs ASC")
    suspend fun getPending(): List<OutboxMessageEntity>

    @Query("SELECT COUNT(*) FROM outbox_queue")
    fun observePendingCount(): Flow<Int>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun enqueue(item: OutboxMessageEntity)

    @Query("UPDATE outbox_queue SET attemptCount = attemptCount + 1, lastError = :error WHERE clientMsgId = :clientMsgId")
    suspend fun recordFailure(clientMsgId: String, error: String?)

    @Query("DELETE FROM outbox_queue WHERE clientMsgId = :clientMsgId")
    suspend fun remove(clientMsgId: String)

    @Query("DELETE FROM outbox_queue")
    suspend fun clearAll()
}

@Dao
interface SirajCommunityDao {
    @Query("SELECT * FROM community_posts ORDER BY createdAtMs DESC")
    suspend fun getAll(): List<CommunityPostEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(items: List<CommunityPostEntity>)

    @Query("DELETE FROM community_posts")
    suspend fun deleteAll()
}

@Dao
interface SirajSafetyDao {
    @Query("SELECT * FROM blocked_handles ORDER BY blockedAtMs DESC")
    suspend fun getBlocked(): List<BlockedHandleEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertBlocked(items: List<BlockedHandleEntity>)

    @Query("DELETE FROM blocked_handles")
    suspend fun deleteAllBlocked()

    @Query("SELECT * FROM safety_reports ORDER BY createdAtMs DESC")
    suspend fun getReports(): List<SafetyReportEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertReports(items: List<SafetyReportEntity>)

    @Query("DELETE FROM safety_reports")
    suspend fun deleteAllReports()
}
