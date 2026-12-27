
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
        assertEquals(0, strategy.score("", JobType.CV_SCORING), "");
        assertEquals(0, strategy.score("    ", JobType.CV_SCORING), "   ");
        assertEquals(0, strategy.score(null, JobType.CV_SCORING), "");
    }

    @Test
    @DisplayName("Ném IllegalArgumentException khi jobType là null")
    void shouldThrowWhenJobTypeIsNull(){
        assertThrows(IllegalArgumentException.class, () -> strategy.score("Java Spring", null));
    }

    @Test
    @DisplayName("Chấm điểm CV không phân biệt hoa thường")
    void shouldScoreCvCaseInsensitively(){
        String text = "JAVA Spring Docker";
        int score = strategy.score(text, JobType.CV_SCORING);
        assertEquals(66, score);
    }

    @Test
    @DisplayName("Cộng thưởng 10 điểm khi CV dài từ 200 ký tự trở lên")
    void shouldAddLengthBonusForLongCv(){
        String text = "java " + "a".repeat(200);
        int score = strategy.score(text, JobType.CV_SCORING);
        assertEquals(52, score);
    }

    @Test
    @DisplayName("Giới hạn điểm CV tối đa ở mức 100")
    void shouldClampCvScoreAt100(){
        String text = "java spring sql docker react git microservices" + "a".repeat(200);
        int score = strategy.score(text, JobType.CV_SCORING);
        assertEquals(100, score);
    }

    @Test
    @DisplayName("Chấm điểm hợp đồng nhiều rủi ro và giới hạn tối thiểu ở mức 0")
    void shouldScoreContractAuditAndClampAtZero(){
        String text = "unlimited liability penalty without notice non-refundable";
        int score = strategy.score(text, JobType.CONTRACT_AUDIT);
        assertEquals(0, score);
    }

    @Test
    @DisplayName("Chấm điểm 100 cho hợp đồng đủ điều khoản và không có rủi ro")
    void shouldScoreContractAuditAndClampAt100(){
        String text = "party payment term confidentiality signature";
        int score = strategy.score(text, JobType.CONTRACT_AUDIT);
        assertEquals(100, score);
    }

    @Test
    @DisplayName("Chấm điểm 60 cho tài liệu khớp 3/5 trường bắt buộc")
    void shouldScoreGeneralReviewAt60(){
        String text = "invoice date total";
        int score = strategy.score(text, JobType.GENERAL_REVIEW);
        assertEquals(60, score);
    }

    @Test
    @DisplayName("Chấm điểm 100 cho tài liệu khớp đủ 5/5 trường bắt buộc")
    void shouldScoreGeneralReviewAt100(){
        String text = "invoice date total vat item";
        int score = strategy.score(text, JobType.GENERAL_REVIEW);
        assertEquals(100, score);
    }

    @Test
    @DisplayName("Trả về tên chiến lược FAST_RULE")
    void shouldReturnStrategyName(){
        assertEquals("FAST_RULE", strategy.getName());
    }
}
