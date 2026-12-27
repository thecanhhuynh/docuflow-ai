package com.docuflow.engine;

import com.docuflow.domain.enums.JobType;
import com.docuflow.engine.model.DocumentInput;

import java.util.List;
import java.util.Locale;
import java.util.stream.Collectors;

public class GeneralReviewProcessor extends AbstractAiProcessor{
    private static final List<String> GENERAL_FIELD_REQUIREDS = List.of(
            "invoice", "date", "total", "vat", "item"
    );

    @Override
    public JobType getSupportedJobType() {
        return JobType.GENERAL_REVIEW;
    }

    @Override
    protected String extractText(DocumentInput input) {
        return input.rawContent().trim().replaceAll("\\s+", " ");
    }

    @Override
    protected String buildSummary(DocumentInput input, String extractedText, int score) {
        List<String> detectedFields = this.findDetectedFields(extractedText);
        int completeness = (detectedFields.size() * 100) / GENERAL_FIELD_REQUIREDS.size();
        return String.format("General review completed (score: %d/100) - Detected %d/%d required field(s) (%d%% complete).",
                score, detectedFields.size(), GENERAL_FIELD_REQUIREDS.size(), completeness);
    }

    @Override
    protected String buildExtractedJson(DocumentInput input, String extractedText) {
        List<String> detectedFields = this.findDetectedFields(extractedText);
        List<String> missing = this.findMissingFields(extractedText);
        int completeness = (detectedFields.size() * 100) / GENERAL_FIELD_REQUIREDS.size();
        return "{\"jobType\":\"GENERAL_REVIEW\",\"detectedFields\":" + toJsonStringArray(detectedFields) + ",\"missingFields\":" + toJsonStringArray(missing) + ",\"completenessPercent\":" + completeness + "}";
    }

    private List<String> findDetectedFields(String extractedText){
        String lower = extractedText.toLowerCase(Locale.ROOT);
        return GENERAL_FIELD_REQUIREDS.stream().filter(lower::contains).toList();
    }

    private List<String> findMissingFields(String extractedText){
        String lower = extractedText.toLowerCase(Locale.ROOT);
        return GENERAL_FIELD_REQUIREDS.stream().filter(i -> !lower.contains(i)).collect(Collectors.toList());
    }
}
