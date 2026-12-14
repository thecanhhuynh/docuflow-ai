package com.docuflow.engine.model;

public class AnalysisResult {
    private final String jobId;
    private final int score;
    private final String summary;
    private final String extractedJson;
    private final long processingTimeMs;

    private AnalysisResult(Builder builder) {
        this.extractedJson = builder.extractedJson;
        this.jobId = builder.jobId;
        this.score = builder.score;
        this.summary = builder.summary;
        this.processingTimeMs = builder.processingTimeMs;
    }

    public static Builder builder() {
        return new Builder();
    }

    public String getJobId() {
        return jobId;
    }

    public int getScore() {
        return score;
    }

    public String getSummary() {
        return summary;
    }

    public String getExtractedJson() {
        return extractedJson;
    }

    public long getProcessingTimeMs() {
        return processingTimeMs;
    }

    public static class Builder {
        private String jobId;
        private int score;
        private String summary;
        private String extractedJson;
        private long processingTimeMs;

        public Builder setJobId(String jobId) {
            this.jobId = jobId;
            return this;
        }

        public Builder setScore(int score) {
            this.score = score;
            return this;
        }

        public Builder setSummary(String summary) {
            this.summary = summary;
            return this;
        }

        public Builder setExtractedJson(String extractedJson) {
            this.extractedJson = extractedJson;
            return this;
        }

        public Builder setProcessingTimeMs(long processingTimeMs) {
            this.processingTimeMs = processingTimeMs;
            return this;
        }

        public AnalysisResult build() {
            if (score < 0 || score > 100) {
                throw new IllegalArgumentException("Score must be between 0 and 100");
            }
            return new AnalysisResult(this);
        }
    }
}
