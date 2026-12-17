package com.docuflow.cache;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.Optional;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

import static org.junit.jupiter.api.Assertions.*;

class InMemoryJobTrackerTest {

    @Test
    @DisplayName("updateProgress validates jobId and progress range 0..100")
    void updateProgress_invalidArgs_throwsException() {
        InMemoryJobTracker tracker = new InMemoryJobTracker();

        assertThrows(IllegalArgumentException.class, () -> tracker.updateProgress(null, 50));
        assertThrows(IllegalArgumentException.class, () -> tracker.updateProgress("   ", 50));
        assertThrows(IllegalArgumentException.class, () -> tracker.updateProgress("job-1", -1));
        assertThrows(IllegalArgumentException.class, () -> tracker.updateProgress("job-1", 101));
    }

    @Test
    @DisplayName("Tracks progress updates, lookup and removal accurately")
    void lifecycle_updateGetRemove_worksCorrectly() {
        InMemoryJobTracker tracker = new InMemoryJobTracker();

        assertEquals(Optional.empty(), tracker.getProgress(null));
        assertEquals(Optional.empty(), tracker.getProgress("job-1"));

        tracker.updateProgress("job-1", 10);
        assertEquals(Optional.of(10), tracker.getProgress("job-1"));
        assertEquals(1, tracker.activeCount());

        tracker.updateProgress("job-1", 100);
        assertEquals(Optional.of(100), tracker.getProgress("job-1"));
        assertEquals(1, tracker.activeCount());

        tracker.remove(null); // should not throw
        tracker.remove("job-1");
        assertEquals(Optional.empty(), tracker.getProgress("job-1"));
        assertEquals(0, tracker.activeCount());
    }

    @Test
    @DisplayName("Thread-safe concurrent updates across multiple threads")
    void concurrentUpdates_doNotLoseEntries() throws InterruptedException {
        InMemoryJobTracker tracker = new InMemoryJobTracker();
        int totalJobs = 200;
        ExecutorService executor = Executors.newFixedThreadPool(8);
        CountDownLatch latch = new CountDownLatch(totalJobs);

        for (int i = 0; i < totalJobs; i++) {
            int idx = i;
            executor.submit(() -> {
                try {
                    tracker.updateProgress("job-" + idx, 50);
                    tracker.updateProgress("job-" + idx, 100);
                } finally {
                    latch.countDown();
                }
            });
        }

        latch.await();
        executor.shutdown();

        assertEquals(totalJobs, tracker.activeCount());
        assertEquals(Optional.of(100), tracker.getProgress("job-0"));
        assertEquals(Optional.of(100), tracker.getProgress("job-199"));
    }
}
