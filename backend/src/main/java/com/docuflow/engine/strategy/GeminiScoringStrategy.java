package com.docuflow.engine.strategy;

import com.docuflow.domain.enums.JobType;
import com.docuflow.domain.exception.AiPermanentException;
import com.docuflow.domain.exception.AiTransientException;
import com.docuflow.engine.model.AiAnalysisOutput;
import com.docuflow.engine.model.DocumentInput;
import org.springframework.http.MediaType;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientResponseException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

public class GeminiScoringStrategy implements AiScoringStrategy {

    private static final Set<String> PERMANENT_FINISH_REASONS = Set.of(
            "SAFETY", "RECITATION", "PROHIBITED_CONTENT", "BLOCKLIST", "SPII"
    );

    private final RestClient restClient;
    private final ObjectMapper objectMapper;
    private final String apiKey;
    private final String model;

    public GeminiScoringStrategy(
            RestClient restClient,
            ObjectMapper objectMapper,
            String apiKey,
            String model) {
        this.restClient = restClient;
        this.objectMapper = objectMapper;
        this.apiKey = apiKey;
        this.model = model;
    }

    @Override
    public int score(String extractedText, JobType jobType) {
        DocumentInput fallbackInput = new DocumentInput("inline", "document.txt", extractedText, jobType, null, null);
        return analyze(fallbackInput, extractedText)
                .map(AiAnalysisOutput::score)
                .orElse(0);
    }

    @Override
    public String getName() {
        return "GeminiScoringStrategy(" + model + ")";
    }

    @Override
    public Optional<AiAnalysisOutput> analyze(DocumentInput input, String extractedText) {
        String prompt = buildPrompt(input, extractedText);

        Map<String, Object> requestBody = Map.of(
                "contents", List.of(
                        Map.of("parts", List.of(Map.of("text", prompt)))
                ),
                "generationConfig", Map.of(
                        "responseMimeType", "application/json",
                        "temperature", 0.2,
                        "thinkingConfig", Map.of("thinkingLevel", "LOW")
                )
        );

        String responseBody;
        try {
            responseBody = restClient.post()
                    .uri("/v1beta/models/{model}:generateContent", model)
                    .header("x-goog-api-key", apiKey)
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(requestBody)
                    .retrieve()
                    .body(String.class);
        } catch (RestClientResponseException ex) {
            int status = ex.getStatusCode().value();
            if (status == 429 || status >= 500) {
                throw new AiTransientException(
                        "Dịch vụ AI đang bận hoặc tạm thời gián đoạn (HTTP " + status + "). Hệ thống sẽ tự động thử lại.",
                        ex
                );
            }
            throw new AiPermanentException(
                    "Yêu cầu phân tích AI bị từ chối (HTTP " + status + "). Vui lòng kiểm tra cấu hình hoặc nội dung tài liệu.",
                    ex
            );
        } catch (ResourceAccessException ex) {
            throw new AiTransientException(
                    "Kết nối tới dịch vụ AI bị quá thời gian hoặc gián đoạn mạng.",
                    ex
            );
        }

        return Optional.of(parseGeminiResponse(responseBody));
    }

    private AiAnalysisOutput parseGeminiResponse(String responseBody) {
        if (responseBody == null || responseBody.isBlank()) {
            throw new AiTransientException("Dịch vụ AI trả về phản hồi rỗng.");
        }
        try {
            JsonNode root = objectMapper.readTree(responseBody);

            JsonNode blockReason = root.path("promptFeedback").path("blockReason");
            if (!blockReason.isMissingNode() && !blockReason.isNull() && !blockReason.asString().isBlank()) {
                throw new AiPermanentException(
                        "Nội dung tài liệu bị bộ lọc an toàn AI từ chối (" + blockReason.asString() + ")."
                );
            }

            JsonNode candidates = root.path("candidates");
            if (!candidates.isArray() || candidates.isEmpty()) {
                throw new AiTransientException("Dịch vụ AI không trả về kết quả phân tích nào.");
            }

            JsonNode firstCandidate = candidates.get(0);
            String finishReason = firstCandidate.path("finishReason").asString("");
            if (PERMANENT_FINISH_REASONS.contains(finishReason)) {
                throw new AiPermanentException(
                        "Nội dung tài liệu bị bộ lọc an toàn AI từ chối (" + finishReason + ")."
                );
            }

            String rawText = firstCandidate.path("content").path("parts").path(0).path("text").asString("");
            String cleanedJson = stripCodeFence(rawText);
            if (cleanedJson.isBlank()) {
                throw new AiTransientException("Dịch vụ AI trả về nội dung phân tích trống.");
            }

            JsonNode parsed = objectMapper.readTree(cleanedJson);
            int score = parsed.path("score").asInt(0);
            String summary = parsed.path("summary").asString("");
            JsonNode extractedNode = parsed.path("extracted");
            String extractedJson = (!extractedNode.isMissingNode() && !extractedNode.isNull())
                    ? objectMapper.writeValueAsString(extractedNode)
                    : "{}";

            return new AiAnalysisOutput(score, summary, extractedJson);
        } catch (AiPermanentException | AiTransientException ex) {
            throw ex;
        } catch (Exception ex) {
            throw new AiTransientException("Không thể đọc định dạng phản hồi từ dịch vụ AI.", ex);
        }
    }

    private String stripCodeFence(String text) {
        if (text == null) {
            return "";
        }
        String trimmed = text.trim();
        if (trimmed.startsWith("```")) {
            int firstNewline = trimmed.indexOf('\n');
            if (firstNewline > 0) {
                trimmed = trimmed.substring(firstNewline + 1);
            }
            if (trimmed.endsWith("```")) {
                trimmed = trimmed.substring(0, trimmed.length() - 3);
            }
        }
        return trimmed.trim();
    }

    private String buildPrompt(DocumentInput input, String extractedText) {
        String roleAndSchema = switch (input.jobType()) {
            case CV_SCORING -> """
                    Bạn là chuyên gia tuyển dụng cấp cao (Tech/HR Recruiter). Hãy phân tích và chấm điểm CV sau bằng tiếng Việt.
                    Trả về DUY NHẤT một JSON hợp lệ theo đúng cấu trúc:
                    {
                      "score": <số nguyên từ 0 đến 100>,
                      "summary": "<tóm tắt đánh giá tổng quan 2-4 câu>",
                      "extracted": {
                        "strengths": ["<điểm mạnh 1>", "<điểm mạnh 2>"],
                        "improvements": ["<điểm cần cải thiện 1>", "<điểm cần cải thiện 2>"],
                        "actionItems": ["<đề xuất hành động cụ thể 1>", "<đề xuất 2>"],
                        "details": {
                          "skills": ["<kỹ năng trích xuất>"],
                          "experienceYears": "<số năm kinh nghiệm ước tính hoặc Không rõ>",
                          "education": "<học vấn hoặc Không rõ>",
                          "jdMatchNotes": "<đánh giá mức độ khớp với JD nếu có ngữ cảnh bổ sung>"
                        }
                      }
                    }
                    """;
            case CONTRACT_AUDIT -> """
                    Bạn là chuyên gia rà soát hợp đồng pháp lý. Hãy phân tích rủi ro và tính đầy đủ của hợp đồng sau bằng tiếng Việt (lưu ý: chỉ mang tính tham khảo).
                    Trả về DUY NHẤT một JSON hợp lệ theo đúng cấu trúc:
                    {
                      "score": <số nguyên từ 0 đến 100, điểm càng cao càng an toàn & đầy đủ>,
                      "summary": "<tóm tắt đánh giá mức độ an toàn của hợp đồng 2-4 câu>",
                      "extracted": {
                        "strengths": ["<điều khoản rõ ràng/có lợi 1>"],
                        "improvements": ["<cảnh báo rủi ro hoặc điều khoản bất lợi 1>"],
                        "actionItems": ["<đề xuất chỉnh sửa/thương lượng 1>"],
                        "details": {
                          "parties": ["<bên A>", "<bên B>"],
                          "contractValue": "<giá trị hợp đồng hoặc Không rõ>",
                          "duration": "<thời hạn hợp đồng hoặc Không rõ>",
                          "missingClauses": ["<điều khoản quan trọng bị thiếu>"],
                          "riskClauses": ["<điều khoản có rủi ro cao>"]
                        }
                      }
                    }
                    """;
            case GENERAL_REVIEW -> """
                    Bạn là chuyên gia biên tập và phân tích tài liệu. Hãy tóm tắt và đánh giá chất lượng tài liệu sau bằng tiếng Việt.
                    Trả về DUY NHẤT một JSON hợp lệ theo đúng cấu trúc:
                    {
                      "score": <số nguyên từ 0 đến 100>,
                      "summary": "<tóm tắt nội dung chính và đánh giá 2-4 câu>",
                      "extracted": {
                        "strengths": ["<điểm tốt về cấu trúc/nội dung 1>"],
                        "improvements": ["<điểm còn thiếu sót hoặc khó hiểu 1>"],
                        "actionItems": ["<đề xuất cải thiện 1>"],
                        "details": {
                          "documentCategory": "<phân loại tài liệu>",
                          "keyPoints": ["<ý chính 1>", "<ý chính 2>"],
                          "toneAndClarity": "<nhận xét văn phong và độ rõ ràng>",
                          "targetAudience": "<đối tượng độc giả phù hợp>"
                        }
                      }
                    }
                    """;
        };

        StringBuilder sb = new StringBuilder(roleAndSchema);
        sb.append("\nTên tài liệu: ").append(input.fileName());
        if (input.referenceContext() != null && !input.referenceContext().isBlank()) {
            sb.append("\n\nNgữ cảnh bổ sung / Yêu cầu trọng tâm từ người dùng:\n")
                    .append(input.referenceContext().trim());
        }
        sb.append("\n\nNội dung tài liệu cần phân tích:\n").append(extractedText);
        return sb.toString();
    }
}
