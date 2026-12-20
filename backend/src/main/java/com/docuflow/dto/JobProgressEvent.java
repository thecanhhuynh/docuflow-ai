package com.docuflow.dto;

import com.docuflow.domain.enums.JobStatus;

import java.time.Instant;

public record JobProgressEvent (
        String jobId,
        JobStatus status,
        int progress,
        Integer score,
        String summary,
        String errorMessage,
        Instant timestamp
){
}
