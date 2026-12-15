package com.docuflow.engine.strategy;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import com.docuflow.domain.enums.JobType;

class FastRuleStrategyTest {
    private FastRuleStrategy strategy;

    @BeforeEach
    void setUp(){
        strategy = new FastRuleStrategy();
    }

    @Test
    @DisplayName("Trả về 0 khi nội dung rỗng hoặc null")
    void shouldReturnZeroWhenTextIsNullOrBlank(){
        assertEquals(0, strategy.score(null, JobType.CV_SCORING));
    }

    @Test
    @DisplayName("Ném IllegalArgumentException khi jobType là null")
    void shouldThrowWhenJobTypeIsNull(){
        assertThrows(IllegalArgumentException.class, () -> strategy.score("Java Spring", null));
    }
}
