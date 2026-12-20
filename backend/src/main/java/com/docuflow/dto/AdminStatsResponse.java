package com.docuflow.dto;

import java.time.Instant;

public record AdminStatsResponse(
        long activeJobs,
        Instant timestamp
) {}