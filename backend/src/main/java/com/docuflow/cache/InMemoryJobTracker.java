package com.docuflow.cache;

import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

public class InMemoryJobTracker {
    private final ConcurrentHashMap<String, Integer> processMap = new ConcurrentHashMap<>();

    public void updateProgress(String jobId, int progress){
        if (jobId == null || jobId.isBlank()) {
            throw new IllegalArgumentException("jobId must not be null or blank");
        }
        if (progress < 0 || progress > 100) {
            throw new IllegalArgumentException("progress must be between 0 and 100");
        }
        processMap.put(jobId, progress);
    }

    public Optional<Integer> getProgress(String jobId){
        if (jobId == null)
            return Optional.empty();
        return Optional.ofNullable(processMap.get(jobId));
    }

    public void remove(String jobId){
        if(jobId != null)
            processMap.remove(jobId);
    }

    public int activeCount(){
        return processMap.size();
    }
}
