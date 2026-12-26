
package com.docuflow.engine.strategy;

import com.docuflow.domain.enums.JobType;
import com.docuflow.engine.model.AiAnalysisOutput;
import com.docuflow.engine.model.DocumentInput;

import java.util.Optional;

/**
 * AiScoringStrategy
 */
public interface AiScoringStrategy {
    int score(String extractedText, JobType jobType);
    String getName();
    default Optional<AiAnalysisOutput> analyze(DocumentInput input, String extractedText){
        return Optional.empty();
    }
}