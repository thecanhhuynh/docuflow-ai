package com.docuflow.dto;

import com.docuflow.domain.enums.JobType;

import java.util.Map;

public record JobStatsResponse(Map<JobType, Long> countByJobType,
                               Map<JobType, Double> averageScoreByJobType,
                               double overallAverageScore, long estimatedTimeMs) {
}
