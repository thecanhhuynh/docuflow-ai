package com.docuflow.cache;

import com.docuflow.domain.enums.JobType;

import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Collectors;

public class JobStatsCalculator {
    public record JobMetric(JobType jobType, int score, long processingTimeMs){}

    public Map<JobType, Long> countByJobType(List<JobMetric> metrics){
        if (metrics == null || metrics.isEmpty()) {
            return Map.of();
        }
        return metrics.stream().filter(m -> m != null && m.jobType() != null)
                .collect(Collectors.groupingBy(JobMetric::jobType, Collectors.counting()));
    }

    public Map<JobType, Double> averageScoreByJobType(List<JobMetric> metrics){
        if (metrics == null || metrics.isEmpty()) {
            return Map.of();
        }
        return metrics.stream().filter(m -> m != null && m.jobType() != null)
                .collect(Collectors.groupingBy(JobMetric::jobType, Collectors.averagingDouble(JobMetric::score)));
    }

    public double overallAverageScore(List<JobMetric> metrics){
        if (metrics == null || metrics.isEmpty()) {
            return 0.0;
        }
        return metrics.stream().filter(m -> m != null && m.jobType() != null)
                .mapToInt(JobMetric::score).average().orElse(0.0);
    }

    public Optional<JobMetric> findHighestScoreJob(List<JobMetric> metrics){
        if (metrics == null || metrics.isEmpty()) {
            return Optional.empty();
        }
        return metrics.stream().filter(m -> m != null && m.jobType() != null)
                .max(Comparator.comparingInt(JobMetric::score));
    }

}
