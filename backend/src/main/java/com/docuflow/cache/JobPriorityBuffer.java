package com.docuflow.cache;

import com.docuflow.domain.enums.UserTier;

import java.time.Instant;
import java.util.Comparator;
import java.util.Optional;
import java.util.PriorityQueue;

public class JobPriorityBuffer {
    private static final Comparator<QueueJob> PRIORITY_COMPARATOR = Comparator
            .comparingInt((QueueJob j) -> j.userTier() == UserTier.PRO ? 0 : 1)
            .thenComparing(QueueJob::createdAt);
    public record QueueJob(String jobId, UserTier userTier, Instant createdAt){}
    private final PriorityQueue<QueueJob> queue = new PriorityQueue<>(PRIORITY_COMPARATOR);

    public synchronized void enqueue(QueueJob job){
        if (job == null || job.jobId() == null || job.jobId().isBlank()
                || job.userTier() == null || job.createdAt() == null){
            throw new IllegalArgumentException("Queued job and its fields (jobId, userTier, createdAt) must not be null or blank");
        }
        queue.offer(job);
    }

    public synchronized Optional<QueueJob> dequeue(){
        return Optional.ofNullable(queue.poll());
    }

    public synchronized Optional<QueueJob> peek(){
        return Optional.ofNullable(queue.peek());
    }

    public synchronized int size(){
        return queue.size();
    }

    public synchronized boolean isEmpty(){
        return queue.isEmpty();
    }
}
