package com.docuflow.dto;

import com.docuflow.domain.enums.JobStatus;
import com.docuflow.domain.enums.JobType;

import java.time.Instant;

public record JobResponse(String id, String fileName,
                          JobType jobType, JobStatus status, Integer progress,
                          Long processingTimeMs, String errorMessage, Instant createdAt, Instant completedAt, JobReportResponse report) {
}
