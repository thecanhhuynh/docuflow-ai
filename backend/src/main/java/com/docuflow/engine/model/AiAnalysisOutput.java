package com.docuflow.engine.model;

public record AiAnalysisOutput(int score, String summary, String extractedJson) {
    public AiAnalysisOutput{
        score = Math.clamp(score, 0, 100);
        summary = summary == null ? "" : summary.trim();
        extractedJson = (extractedJson == null || extractedJson.isBlank()) ? "{}" : extractedJson;
    }
}
