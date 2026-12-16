package com.docuflow.engine;

import com.docuflow.domain.enums.JobType;
import com.docuflow.engine.model.DocumentInput;

import java.util.List;
import java.util.Locale;
import java.util.stream.Collectors;

public class CvScoringProcessor extends AbstractAiProcessor{
    private final static List<String> CV_KEYWORDS = List.of("java", "spring", "sql", "docker", "react", "git", "microservices");
    @Override
    public JobType getSupportedJobType() {
        return JobType.CV_SCORING;
    }

    @Override
    protected String extractText(DocumentInput input) {
        return input.rawContent().trim().replaceAll("\\s+", " ");
    }

    @Override
    protected String buildSummary(DocumentInput input, String extractedText, int score) {
        String level = score >= 80 ? "Strong candidate" : score >= 50 ? "Moderate fit" : "Needs improvement";
        return String.format("CV analysis completed (score: %d/100) - %s. Matched %d skill(s).",
                score, level, matchedSkills(extractedText).size());
    }

    @Override
    protected String buildExtractedJson(DocumentInput input, String extractedText) {
        List<String> matchedSkills = matchedSkills(extractedText);
        int wordCount = extractedText.isBlank() ? 0 : extractedText.split("\\s+").length;
        return "{\"jobType\":\"CV_SCORING\",\"matchedSkills\":" + toJsonStringArray(matchedSkills)
                + ",\"wordCount\":" + wordCount + "}";
    }

    private List<String> matchedSkills(String extractedText){
        return CV_KEYWORDS.stream()
                .filter(k -> extractedText.toLowerCase(Locale.ROOT).contains(k.toLowerCase(Locale.ROOT)))
                .collect(Collectors.toList());
    }
}
