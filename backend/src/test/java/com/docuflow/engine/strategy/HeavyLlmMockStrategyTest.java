package com.docuflow.engine.strategy;

import com.docuflow.domain.enums.JobType;
import com.docuflow.domain.exception.AiInferenceTimeoutException;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

public class HeavyLlmMockStrategyTest {

    @Test
    void shouldThrowWhenConstructorArgsInvalid(){
        assertThrows(IllegalArgumentException.class, () -> new HeavyLlmMockStrategy(-1, 0.0));
        assertThrows(IllegalArgumentException.class, () -> new HeavyLlmMockStrategy(0, -0.1));
        assertThrows(IllegalArgumentException.class, () -> new HeavyLlmMockStrategy(0, 1.1));
    }

    @Test
    void shouldDelayAndScoreWhenFailureRateIsZero(){
        AiScoringStrategy strategy = new HeavyLlmMockStrategy(50, 0.0);
        long start = System.currentTimeMillis();
        int score = strategy.score("java spring", JobType.CV_SCORING);
        long elapsedMs = System.currentTimeMillis() - start;

        assertTrue(elapsedMs >= 45);
        assertEquals(54, score);
    }

    @Test
    void shouldThrowTimeoutExceptionWhenFailureRateIsOne(){
        AiScoringStrategy strategy = new HeavyLlmMockStrategy(0, 1.0);

        AiInferenceTimeoutException ex = assertThrows(
                AiInferenceTimeoutException.class, () -> strategy.score("java spring", JobType.CV_SCORING)
        );

        assertEquals("AI_INFERENCE_TIMEOUT", ex.getErrorCode());
    }

    @Test
    void shouldAddBonusForLongTextAndClampAt100(){
        AiScoringStrategy strategy = new HeavyLlmMockStrategy(0, 0.0);
        String longText = "java " + "a".repeat(300);
        assertEquals(57, strategy.score(longText, JobType.CV_SCORING));

        String fullInvoice = "invoice date total vat item " + "a".repeat(300);
        assertEquals(100, strategy.score(fullInvoice, JobType.GENERAL_REVIEW));
    }

    @Test
    void shouldReturnStrategyName(){
        assertEquals("HEAVY_LLM_MOCK", new HeavyLlmMockStrategy().getName());
    }
}
