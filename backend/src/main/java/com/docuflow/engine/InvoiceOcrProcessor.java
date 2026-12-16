package com.docuflow.engine;

import com.docuflow.domain.enums.JobType;
import com.docuflow.engine.model.DocumentInput;

import java.util.List;
import java.util.Locale;
import java.util.stream.Collectors;

public class InvoiceOcrProcessor extends AbstractAiProcessor{
    private static final List<String> INVOICE_REQUIRED_FIELDS = List.of(
            "invoice", "date", "total", "vat", "item"
    );
    @Override
    public JobType getSupportedJobType() {
        return JobType.INVOICE_OCR;
    }

    @Override
    protected String extractText(DocumentInput input) {
        return input.rawContent().trim().replaceAll("\\s+", " ");
    }

    @Override
    protected String buildSummary(DocumentInput input, String extractedText, int score) {
        List<String> detectedFields = this.findDetectedFields(extractedText);
        int completeness = (detectedFields.size() * 100) / INVOICE_REQUIRED_FIELDS.size();
        return String.format("Invoice OCR completed (score: %d/100) - Detected %d/%d required field(s) (%d%% complete).",
                score, detectedFields.size(), INVOICE_REQUIRED_FIELDS.size(), completeness);
    }

    @Override
    protected String buildExtractedJson(DocumentInput input, String extractedText) {
        List<String> detectedFields = this.findDetectedFields(extractedText);
        List<String> missing = this.findMissingFields(extractedText);
        int completeness = (detectedFields.size() * 100) / INVOICE_REQUIRED_FIELDS.size();
        return "{\"jobType\":\"INVOICE_OCR\",\"detectedFields\":" + toJsonStringArray(detectedFields) + ",\"missingFields\":" + toJsonStringArray(missing) + ",\"completenessPercent\":" + completeness + "}";
    }

    private List<String> findDetectedFields(String extractedText){
        String lower = extractedText.toLowerCase(Locale.ROOT);
        return INVOICE_REQUIRED_FIELDS.stream().filter(lower::contains).toList();
    }

    private List<String> findMissingFields(String extractedText){
        String lower = extractedText.toLowerCase(Locale.ROOT);
        return INVOICE_REQUIRED_FIELDS.stream().filter(i -> !lower.contains(i)).collect(Collectors.toList());
    }
}
