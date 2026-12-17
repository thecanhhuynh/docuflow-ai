package com.docuflow.cache;

import com.docuflow.cache.JobPriorityBuffer.QueueJob;
import com.docuflow.domain.enums.UserTier;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;

class JobPriorityBufferTest {

    @Test
    @DisplayName("Empty buffer returns empty Optional on peek and dequeue")
    void emptyBuffer_returnsEmpty() {
        JobPriorityBuffer buffer = new JobPriorityBuffer();

        assertTrue(buffer.isEmpty());
        assertEquals(0, buffer.size());
        assertEquals(Optional.empty(), buffer.peek());
        assertEquals(Optional.empty(), buffer.dequeue());
    }

    @Test
    @DisplayName("Invalid QueueJob throws IllegalArgumentException")
    void enqueue_invalidJob_throwsException() {
        JobPriorityBuffer buffer = new JobPriorityBuffer();
        Instant now = Instant.now();

        assertThrows(IllegalArgumentException.class, () -> buffer.enqueue(null));
        assertThrows(IllegalArgumentException.class, () -> buffer.enqueue(new QueueJob(null, UserTier.FREE, now)));
        assertThrows(IllegalArgumentException.class, () -> buffer.enqueue(new QueueJob("  ", UserTier.FREE, now)));
        assertThrows(IllegalArgumentException.class, () -> buffer.enqueue(new QueueJob("j1", null, now)));
        assertThrows(IllegalArgumentException.class, () -> buffer.enqueue(new QueueJob("j1", UserTier.PRO, null)));
    }

    @Test
    @DisplayName("PRO jobs are dequeued before FREE jobs regardless of arrival time, FIFO within same tier")
    void dequeue_ordersProBeforeFreeAndFifoWithinTier() {
        JobPriorityBuffer buffer = new JobPriorityBuffer();
        Instant t1 = Instant.parse("2026-12-17T08:00:00Z");
        Instant t2 = Instant.parse("2026-12-17T08:01:00Z");
        Instant t3 = Instant.parse("2026-12-17T08:02:00Z");
        Instant t4 = Instant.parse("2026-12-17T08:03:00Z");

        buffer.enqueue(new QueueJob("free-1", UserTier.FREE, t1));
        buffer.enqueue(new QueueJob("pro-2", UserTier.PRO, t4));
        buffer.enqueue(new QueueJob("free-2", UserTier.FREE, t2));
        buffer.enqueue(new QueueJob("pro-1", UserTier.PRO, t3));

        assertEquals(4, buffer.size());
        assertEquals("pro-1", buffer.peek().orElseThrow().jobId());

        assertEquals("pro-1", buffer.dequeue().orElseThrow().jobId());
        assertEquals("pro-2", buffer.dequeue().orElseThrow().jobId());
        assertEquals("free-1", buffer.dequeue().orElseThrow().jobId());
        assertEquals("free-2", buffer.dequeue().orElseThrow().jobId());
        assertTrue(buffer.isEmpty());
    }
}
