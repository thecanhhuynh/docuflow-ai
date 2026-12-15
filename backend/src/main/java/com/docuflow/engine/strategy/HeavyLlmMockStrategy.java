package com.docuflow.engine.strategy;

import java.util.concurrent.ThreadLocalRandom;

import com.docuflow.domain.enums.JobType;
import com.docuflow.domain.exception.AiInferenceTimeoutException;

public class HeavyLlmMockStrategy implements AiScoringStrategy{

    private final long delayMs;
    private final double failureRate;
    private final AiScoringStrategy fallbackStrategy = new FastRuleStrategy();

    public HeavyLlmMockStrategy(long delayMs, double failureRate){
        if(delayMs < 0 || (failureRate < 0.0 || failureRate > 1.0))
            throw new IllegalArgumentException("Invalid Values");
        this.delayMs = delayMs;
        this.failureRate = failureRate;
    }

    public HeavyLlmMockStrategy(){
        this(1500, 0.1);
    }

    @Override
    public int score(String extractedText, JobType jobType){
        if(jobType == null)
            throw new IllegalArgumentException("Missing job type");

        if(extractedText == null || extractedText.isBlank())
            return 0;

        if(this.delayMs < 0){
            try{
                Thread.sleep(delayMs);
            }
            catch(InterruptedException e){
                Thread.currentThread().interrupt();
                throw new AiInferenceTimeoutException("AI scoring interrupted", e);
            }
        }

        if(failureRate > 0 && ThreadLocalRandom.current().nextDouble() < failureRate){
            throw new AiInferenceTimeoutException("LLM inference timed out after " + delayMs + "ms");
        }
        int baseScore = fallbackStrategy.score(extractedText, jobType);
        return extractedText.length() >= 300 ? Math.clamp(baseScore + 5, 0, 100) : baseScore;
    }

    @Override
    public String getName(){
        return "HEAVY_LLM_MOCK";
    }
}
