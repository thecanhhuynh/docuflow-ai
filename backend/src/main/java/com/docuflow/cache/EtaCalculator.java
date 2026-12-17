package com.docuflow.cache;

import java.util.ArrayDeque;
import java.util.Deque;

public class EtaCalculator {
    private static final int DEFAULT_WINDOW_SIZE = 20;
    private final int maxWindowSize;
    private final Deque<Long> window = new ArrayDeque<>();
    private long runningSum = 0;

    public EtaCalculator(){
        this(DEFAULT_WINDOW_SIZE);
    }

    public EtaCalculator(int maxWindowSize){
        if (maxWindowSize <= 0) {
            throw new IllegalArgumentException("maxWindowSize must be greater than 0");
        }
        this.maxWindowSize = maxWindowSize;
    }

    public synchronized void record(long processingTimeMs){
        if (processingTimeMs < 0) {
            throw new IllegalArgumentException("processingTimeMs must not be negative");
        }

        if (window.size() == maxWindowSize){
            long removed = window.pollFirst();
            runningSum -= removed;
        }
        window.add(processingTimeMs);
        runningSum += processingTimeMs;
    }

    public synchronized long getEstimatedTimeMs(){
        if (window.isEmpty()) return 0L;
        return runningSum / window.size();
    }
    public synchronized int getSampleCount(){
        return window.size();
    }
}
