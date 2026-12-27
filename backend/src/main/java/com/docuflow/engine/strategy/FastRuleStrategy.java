
package com.docuflow.engine.strategy;

import java.util.List;

import com.docuflow.domain.enums.JobType;

/**
 * FastRuleStrategy
 */
public class FastRuleStrategy implements AiScoringStrategy {
    private static final List<String> CV_KEYWORDS = List.of(
            "java", "spring", "sql", "docker", "react", "git", "microservices");

    private static final List<String> CONTRACT_REQUIRED_CLAUSES = List.of(
            "party", "payment", "term", "confidentiality", "signature"
    );

    private static final List<String> CONTRACT_RISK_KEYWORDS = List.of(
            "unlimited liability", "penalty", "without notice", "non-refundable"
    );

    private static final List<String> INVOICE_REQUIRED_FIELDS = List.of(
            "invoice", "date", "total", "vat", "item"
    );
    @Override
    public int score(String extractedText, JobType jobType){
        if(jobType == null){
            throw new IllegalArgumentException("Missing job type");
        }
        
        if(extractedText == null || extractedText.isBlank()){
            return 0;
        }

        String lowerText = extractedText.toLowerCase();

        int rawScore = switch(jobType) {
            case CV_SCORING -> scoreCv(lowerText);
            case CONTRACT_AUDIT -> scoreContract(lowerText);
            case GENERAL_REVIEW -> scoreInvoice(lowerText);
        };
        return Math.clamp(rawScore, 0, 100);
    }

    private int scoreCv(String text){
        long matches = CV_KEYWORDS.stream().filter(text::contains).count();
        int score = 30 + (int) matches * 12;
        return text.length() >= 200 ? score + 10 : score;
    }

    private int scoreContract(String text) {
        long requires = CONTRACT_REQUIRED_CLAUSES.stream().filter(clause -> !text.contains(clause)).count();
        long risks = CONTRACT_RISK_KEYWORDS.stream().filter(text::contains).count();
        return 100 - (int)requires * 12 - (int)risks * 15;
    }

    private int scoreInvoice(String text) {
        long matches = INVOICE_REQUIRED_FIELDS.stream().filter(text::contains).count();
        return (int) matches * 20;
    }

    @Override
    public String getName() {
        return "FAST_RULE";
    }
}