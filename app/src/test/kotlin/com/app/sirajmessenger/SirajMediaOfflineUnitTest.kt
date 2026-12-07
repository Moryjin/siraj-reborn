package com.app.sirajmessenger

import com.app.sirajmessenger.data.media.SirajMediaEngine
import com.app.sirajmessenger.data.offline.OfflineStoreForwardQueue
import com.app.sirajmessenger.data.offline.QueuedOfflinePacket
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class SirajMediaOfflineUnitTest {

    @Test
    fun waveformDownsamplerNormalizesAndCapsBars() {
        val raw = (1..100).map { it * 2 }
        val bars = SirajMediaEngine.downsampleWaveform(raw, targetBars = 20)
        assertEquals(20, bars.size)
        assertTrue(bars.all { it in 8..100 })
        assertEquals(20, SirajMediaEngine.downsampleWaveform(emptyList(), targetBars = 20).size)
    }

    @Test
    fun lruCacheEvictsOldestFilesWhenLimitExceeded() {
        val tempDir = File(System.getProperty("java.io.tmpdir"), "siraj_lru_test_${System.currentTimeMillis()}")
        tempDir.mkdirs()
        try {
            val f1 = File(tempDir, "old.bin").apply { writeBytes(ByteArray(400)); setLastModified(1000L) }
            val f2 = File(tempDir, "mid.bin").apply { writeBytes(ByteArray(400)); setLastModified(2000L) }
            val f3 = File(tempDir, "new.bin").apply { writeBytes(ByteArray(400)); setLastModified(3000L) }

            val remaining = SirajMediaEngine.enforceLruCacheLimit(tempDir, maxBytes = 850L)
            assertTrue(remaining <= 850L)
            assertFalse(f1.exists())
            assertTrue(f2.exists())
            assertTrue(f3.exists())
        } finally {
            tempDir.deleteRecursively()
        }
    }

    @Test
    fun offlineStoreForwardQueueDeduplicatesAndDrainsByRoom() {
        val queue = OfflineStoreForwardQueue(maxCapacity = 3)
        queue.enqueue(QueuedOfflinePacket("p1", "SIRAJ-AAAA", "{}"))
        queue.enqueue(QueuedOfflinePacket("p1", "SIRAJ-AAAA", "{}")) // duplicate ignored
        queue.enqueue(QueuedOfflinePacket("p2", "SIRAJ-BBBB", "{}"))
        queue.enqueue(QueuedOfflinePacket("p3", "SIRAJ-AAAA", "{}"))

        assertEquals(2, queue.pendingCount("siraj-aaaa"))
        assertEquals(1, queue.pendingCount("SIRAJ-BBBB"))

        val drainedA = queue.drainForRoom("SIRAJ-AAAA")
        assertEquals(listOf("p1", "p3"), drainedA.map { it.id })
        assertEquals(0, queue.pendingCount("SIRAJ-AAAA"))
        assertEquals(1, queue.pendingCount("SIRAJ-BBBB"))
    }
}
