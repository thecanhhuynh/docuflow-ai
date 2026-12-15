
package com.docuflow.engine.strategy;

import com.docuflow.domain.enums.JobType;

/**
 * AiScoringStrategy
 */
public interface AiScoringStrategy {
    int score(String extractedText, JobType jobType);
    String getName();
}