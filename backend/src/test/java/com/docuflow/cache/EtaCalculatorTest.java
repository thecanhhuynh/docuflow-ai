package com.docuflow.cache;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class EtaCalculatorTest {

    @Test
    @DisplayName("Invalid maxWindowSize throws IllegalArgumentException")
    void constructor_invalidWindowSize_throwsException() {
        assertThrows(IllegalArgumentException.class, () -> new EtaCalculator(0));
        assertThrows(IllegalArgumentException.class, () -> new EtaCalculator(-5));
    }

    @Test
    @DisplayName("Negative processingTimeMs throws IllegalArgumentException")
    void record_negativeTime_throwsException() {
        EtaCalculator calculator = new EtaCalculator();
        assertThrows(IllegalArgumentException.class, () -> calculator.record(-1));
    }

    @Test
    @DisplayName("Empty calculator returns 0ms ETA and 0 samples")
    void emptyCalculator_returnsZero() {
        EtaCalculator calculator = new EtaCalculator();
        assertEquals(0L, calculator.getEstimatedTimeMs());
        assertEquals(0, calculator.getSampleCount());
    }

    @Test
    @DisplayName("Sliding window evicts oldest values after exceeding 20 samples")
    void record_moreThan20Samples_keepsLatest20() {
        EtaCalculator calculator = new EtaCalculator();

        // First 20 jobs take 1000ms each
        for (int i = 0; i < 20; i++) {
            calculator.record(1000L);
        }
        assertEquals(20, calculator.getSampleCount());
        assertEquals(1000L, calculator.getEstimatedTimeMs());

        // Next 20 jobs take 2000ms each -> should completely evict the old 1000ms values
        for (int i = 0; i < 20; i++) {
            calculator.record(2000L);
        }
        assertEquals(20, calculator.getSampleCount());
        assertEquals(2000L, calculator.getEstimatedTimeMs());
    }

    @Test
    @DisplayName("Custom window size computes exact moving average")
    void customWindowSize_computesExactMovingAverage() {
        EtaCalculator calculator = new EtaCalculator(3);

        calculator.record(100L);
        calculator.record(200L);
        calculator.record(300L);
        assertEquals(200L, calculator.getEstimatedTimeMs());

        // Evicts 100 -> window is [200, 300, 700] -> avg = 400
        calculator.record(700L);
        assertEquals(3, calculator.getSampleCount());
        assertEquals(400L, calculator.getEstimatedTimeMs());
    }
}
