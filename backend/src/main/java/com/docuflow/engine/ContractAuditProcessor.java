package com.docuflow.engine;

import com.docuflow.domain.enums.JobType;
import com.docuflow.engine.model.DocumentInput;

import java.util.List;
import java.util.Locale;
import java.util.stream.Collectors;

public class ContractAuditProcessor extends AbstractAiProcessor{

    private static final List<String> CONTRACT_REQUIRED_CLAUSES = List.of(
            "party", "payment", "term", "confidentiality", "signature"
    );

    private static final List<String> CONTRACT_RISK_KEYWORDS = List.of(
            "unlimited liability", "penalty", "without notice", "non-refundable"
    );

    @Override
    public JobType getSupportedJobType() {
        return JobType.CONTRACT_AUDIT;
    }

    @Override
    protected String extractText(DocumentInput input) {
        return input.rawContent().trim().replaceAll("\\s+", " ");
    }

    @Override
    protected String buildSummary(DocumentInput input, String extractedText, int score) {
        List<String> missing = this.findMissingClauses(extractedText);
        List<String> risks = this.findRiskKeywords(extractedText);
        String riskLevel = score >= 80 ? "LOW risk" : score >= 50 ? "MEDIUM risk" : "HIGH risk";

        return String.format("Contract audit completed (score: %d/100) - %s. Missing %d clause(s), detected %d risk keyword(s).",
                score, riskLevel, missing.size(), risks.size());
    }

    @Override
    protected String buildExtractedJson(DocumentInput input, String extractedText) {
        List<String> missing = this.findMissingClauses(extractedText);
        List<String> risks = this.findRiskKeywords(extractedText);

        return "{\"jobType\":\"CONTRACT_AUDIT\",\"missingClauses\":"
                + toJsonStringArray(missing) + ",\"riskKeywords\":"
                + toJsonStringArray(risks) + "}";
    }

    private List<String> findMissingClauses(String extractedText){
        String lower = extractedText.toLowerCase(Locale.ROOT);
        return CONTRACT_REQUIRED_CLAUSES.stream().filter(c -> !lower.contains(c)).collect(Collectors.toList());
    }

    private List<String> findRiskKeywords(String extractedText){
        String lower = extractedText.toLowerCase(Locale.ROOT);
        return CONTRACT_RISK_KEYWORDS.stream().filter(lower::contains).toList();
    }

}
