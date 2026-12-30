package com.docuflow.engine.strategy;

import com.docuflow.domain.enums.JobType;
import com.docuflow.domain.enums.UserTier;
import com.docuflow.domain.exception.AiPermanentException;
import com.docuflow.domain.exception.AiTransientException;
import com.docuflow.engine.model.AiAnalysisOutput;
import com.docuflow.engine.model.DocumentInput;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;
import tools.jackson.databind.ObjectMapper;

import java.util.Optional;

import static org.hamcrest.Matchers.containsString;
import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.*;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withStatus;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

class GeminiScoringStrategyTest {

    private MockRestServiceServer mockServer;
    private GeminiScoringStrategy strategy;
    private ObjectMapper objectMapper;

    @BeforeEach
    void setUp() {
        objectMapper = new ObjectMapper();
        RestClient.Builder builder = RestClient.builder().baseUrl("https://generativelanguage.googleapis.com");
        mockServer = MockRestServiceServer.bindTo(builder).build();
        strategy = new GeminiScoringStrategy(builder.build(), objectMapper, "test-api-key", "gemini-4-hydrogen");
    }

    private DocumentInput sampleCvInput() {
        return new DocumentInput(
                "job-1",
                "resume.pdf",
                "Senior Java Spring Boot developer with 5 years of RabbitMQ and MySQL experience.",
                JobType.CV_SCORING,
                UserTier.PRO,
                "Tuyển Backend Java Spring Boot tối thiểu 3 năm kinh nghiệm"
        );
    }

    @Test
    void analyze_ValidJsonResponse_ShouldReturnStructuredAiAnalysisOutput() {
        String innerJson = """
                {
                  "score": 88,
                  "summary": "Ứng viên có nền tảng Java Spring Boot rất tốt.",
                  "extracted": {
                    "strengths": ["5 năm kinh nghiệm Java", "Có kinh nghiệm RabbitMQ"],
                    "improvements": ["Thiếu số liệu thành tích cụ thể"],
                    "actionItems": ["Bổ sung KPI dự án"],
                    "details": {
                      "skills": ["Java", "Spring Boot", "RabbitMQ", "MySQL"],
                      "experienceYears": "5 năm"
                    }
                  }
                }
                """;
        String geminiEnvelope = objectMapper.writeValueAsString(
                java.util.Map.of("candidates", java.util.List.of(
                        java.util.Map.of(
                                "finishReason", "STOP",
                                "content", java.util.Map.of(
                                        "parts", java.util.List.of(java.util.Map.of("text", innerJson))
                                )
                        )
                ))
        );

        mockServer.expect(requestTo("https://generativelanguage.googleapis.com/v1beta/models/gemini-4-hydrogen:generateContent"))
                .andExpect(method(HttpMethod.POST))
                .andExpect(header("x-goog-api-key", "test-api-key"))
                .andExpect(content().string(containsString("application/json")))
                .andExpect(content().string(containsString("Tuyển Backend Java Spring Boot")))
                .andRespond(withSuccess(geminiEnvelope, MediaType.APPLICATION_JSON));

        Optional<AiAnalysisOutput> output = strategy.analyze(sampleCvInput(), sampleCvInput().rawContent());

        assertTrue(output.isPresent());
        assertEquals(88, output.get().score());
        assertEquals("Ứng viên có nền tảng Java Spring Boot rất tốt.", output.get().summary());
        assertTrue(output.get().extractedJson().contains("RabbitMQ"));
        mockServer.verify();
    }

    @Test
    void analyze_MarkdownFencedJson_ShouldStripFenceAndParseSuccessfully() {
        String fencedText = "```json\n{\"score\":75,\"summary\":\"OK\",\"extracted\":{\"strengths\":[\"Good\"]}}\n```";
        String geminiEnvelope = objectMapper.writeValueAsString(
                java.util.Map.of("candidates", java.util.List.of(
                        java.util.Map.of(
                                "finishReason", "STOP",
                                "content", java.util.Map.of(
                                        "parts", java.util.List.of(java.util.Map.of("text", fencedText))
                                )
                        )
                ))
        );

        mockServer.expect(requestTo("https://generativelanguage.googleapis.com/v1beta/models/gemini-4-hydrogen:generateContent"))
                .andRespond(withSuccess(geminiEnvelope, MediaType.APPLICATION_JSON));

        Optional<AiAnalysisOutput> output = strategy.analyze(sampleCvInput(), sampleCvInput().rawContent());

        assertTrue(output.isPresent());
        assertEquals(75, output.get().score());
        assertTrue(output.get().extractedJson().contains("Good"));
    }

    @Test
    void analyze_SafetyBlocked_ShouldThrowAiPermanentException() {
        String geminiEnvelope = """
                {
                  "candidates": [
                    { "finishReason": "SAFETY" }
                  ]
                }
                """;
        mockServer.expect(requestTo("https://generativelanguage.googleapis.com/v1beta/models/gemini-4-hydrogen:generateContent"))
                .andRespond(withSuccess(geminiEnvelope, MediaType.APPLICATION_JSON));

        assertThrows(AiPermanentException.class,
                () -> strategy.analyze(sampleCvInput(), sampleCvInput().rawContent()));
    }

    @Test
    void analyze_Http429RateLimit_ShouldThrowAiTransientException() {
        mockServer.expect(requestTo("https://generativelanguage.googleapis.com/v1beta/models/gemini-4-hydrogen:generateContent"))
                .andRespond(withStatus(HttpStatus.TOO_MANY_REQUESTS).body("{\"error\":\"rate limit\"}"));

        assertThrows(AiTransientException.class,
                () -> strategy.analyze(sampleCvInput(), sampleCvInput().rawContent()));
    }

    @Test
    void analyze_Http503ServerError_ShouldThrowAiTransientException() {
        mockServer.expect(requestTo("https://generativelanguage.googleapis.com/v1beta/models/gemini-4-hydrogen:generateContent"))
                .andRespond(withStatus(HttpStatus.SERVICE_UNAVAILABLE).body("{\"error\":\"overloaded\"}"));

        assertThrows(AiTransientException.class,
                () -> strategy.analyze(sampleCvInput(), sampleCvInput().rawContent()));
    }

    @Test
    void analyze_Http400BadRequest_ShouldThrowAiPermanentException() {
        mockServer.expect(requestTo("https://generativelanguage.googleapis.com/v1beta/models/gemini-4-hydrogen:generateContent"))
                .andRespond(withStatus(HttpStatus.BAD_REQUEST).body("{\"error\":\"invalid argument\"}"));

        assertThrows(AiPermanentException.class,
                () -> strategy.analyze(sampleCvInput(), sampleCvInput().rawContent()));
    }
}
