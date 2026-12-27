package com.docuflow.cache;

import com.docuflow.cache.JobStatsCalculator.JobMetric;
import com.docuflow.domain.enums.JobType;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;

class JobStatsCalculatorTest {

    private JobStatsCalculator calculator;

    @BeforeEach
    void setUp() {
        calculator = new JobStatsCalculator();
    }

    @Test
    @DisplayName("Null or empty metrics returns safe empty defaults")
    void nullOrEmpty_returnsSafeDefaults() {
        assertEquals(Map.of(), calculator.countByJobType(null));
        assertEquals(Map.of(), calculator.countByJobType(List.of()));
        assertEquals(Map.of(), calculator.averageScoreByJobType(null));
        assertEquals(0.0, calculator.overallAverageScore(List.of()));
        assertEquals(Optional.empty(), calculator.findHighestScoreJob(null));
    }

    @Test
    @DisplayName("Computes counts, average scores by JobType, overall average and highest score job")
    void statsCalculations_validMetrics_returnsAccurateResults() {
        List<JobMetric> metrics = Arrays.asList(
                new JobMetric(JobType.CV_SCORING, 80, 1200),
                new JobMetric(JobType.CV_SCORING, 100, 1500),
                new JobMetric(JobType.CONTRACT_AUDIT, 70, 2400),
                new JobMetric(JobType.GENERAL_REVIEW, 90, 1800),
                null,
                new JobMetric(null, 50, 1000)
        );

        Map<JobType, Long> counts = calculator.countByJobType(metrics);
        assertEquals(2L, counts.get(JobType.CV_SCORING));
        assertEquals(1L, counts.get(JobType.CONTRACT_AUDIT));
        assertEquals(1L, counts.get(JobType.GENERAL_REVIEW));
        assertEquals(3, counts.size());

        Map<JobType, Double> averages = calculator.averageScoreByJobType(metrics);
        assertEquals(90.0, averages.get(JobType.CV_SCORING), 0.001);
        assertEquals(70.0, averages.get(JobType.CONTRACT_AUDIT), 0.001);
        assertEquals(90.0, averages.get(JobType.GENERAL_REVIEW), 0.001);

        assertEquals(85.0, calculator.overallAverageScore(metrics), 0.001);

        JobMetric highest = calculator.findHighestScoreJob(metrics).orElseThrow();
        assertEquals(JobType.CV_SCORING, highest.jobType());
        assertEquals(100, highest.score());
    }
}
