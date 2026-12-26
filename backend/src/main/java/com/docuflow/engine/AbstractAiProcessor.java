package com.docuflow.engine;

import com.docuflow.domain.enums.JobStatus;
import com.docuflow.domain.enums.JobType;
import com.docuflow.domain.exception.InvalidDocumentException;
import com.docuflow.engine.model.AiAnalysisOutput;
import com.docuflow.engine.model.AnalysisResult;
import com.docuflow.engine.model.DocumentInput;
import com.docuflow.engine.strategy.AiScoringStrategy;

import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.function.BiConsumer;
import java.util.stream.Collectors;

public abstract class AbstractAiProcessor {
    private final static Set<String> ALLOWED_EXTENSIONS = Set.of(".txt", ".pdf", ".docx", ".md", ".json");
    private final static int MAX_FILE_NAME_LENGTH = 255;
    private final static int MIN_CONTENT_LENGTH = 20;
    private final static int MAX_CONTENT_LENGTH = 50_000;

    public abstract JobType getSupportedJobType();
    protected abstract String extractText(DocumentInput input);

    public final AnalysisResult process(DocumentInput input, AiScoringStrategy strategy){
        return process(input, strategy, null);
    }

    public final AnalysisResult process(DocumentInput input, AiScoringStrategy strategy, BiConsumer<JobStatus, Integer> progressListener){
        if(strategy == null)
            throw new IllegalArgumentException("Invalid Strategy");
        validate(input);
        notifyProgress(progressListener, JobStatus.QUEUED, 10);

        long startTime = System.nanoTime();
        String extractedText = extractText(input);
        notifyProgress(progressListener, JobStatus.EXTRACTING, 30);

        Optional<AiAnalysisOutput> richResult = strategy.analyze(input, extractedText);
        if (richResult.isPresent()){
            notifyProgress(progressListener, JobStatus.ANALYZING, 70);
            long processingTimeMs = (System.nanoTime() - startTime) / 1_000_000;
            AnalysisResult result = AnalysisResult.builder()
                    .setJobId(input.jobId())
                    .setScore(richResult.get().score())
                    .setSummary(richResult.get().summary())
                    .setExtractedJson(richResult.get().extractedJson())
                    .setProcessingTimeMs(processingTimeMs).build();

            notifyProgress(progressListener, JobStatus.COMPLETED, 100);
            return result;
        }
        else {
            int score = analyze(extractedText, strategy);
            notifyProgress(progressListener, JobStatus.ANALYZING, 70);

            long processingTimeMs = (System.nanoTime() - startTime) / 1_000_000;

            AnalysisResult result = buildReport(input, extractedText, score, processingTimeMs);
            notifyProgress(progressListener, JobStatus.COMPLETED, 100);
            return result;
        }
    }

    protected final void validate(DocumentInput input){
        if (input == null) {
            throw new InvalidDocumentException("Document input must not be null");
        }
        if (input.fileName() == null || input.fileName().isBlank()) {
            throw new InvalidDocumentException("File name must not be null or blank");
        }
        if (input.fileName().length() > MAX_FILE_NAME_LENGTH) {
            throw new InvalidDocumentException("File name exceeds max length of " + MAX_FILE_NAME_LENGTH + " characters");
        }

        String lowerFileName = input.fileName().trim().toLowerCase();
        boolean validExtension = ALLOWED_EXTENSIONS.stream().anyMatch(lowerFileName::endsWith);
        if (!validExtension) {
            throw new InvalidDocumentException("Unsupported file extension: " + input.fileName());
        }

        if (input.rawContent() == null || input.rawContent().isBlank()) {
            throw new InvalidDocumentException("Document content must not be null or blank");
        }
        if (input.rawContent().length() < MIN_CONTENT_LENGTH || input.rawContent().length() > MAX_CONTENT_LENGTH) {
            throw new InvalidDocumentException(
                    "Document content length must be between " + MIN_CONTENT_LENGTH + " and " + MAX_CONTENT_LENGTH + " characters");
        }
        if (input.jobType() == null || input.jobType() != getSupportedJobType()) {
            throw new InvalidDocumentException(
                    "Invalid jobType: " + input.jobType() + ", expected: " + getSupportedJobType());
        }
        validateSpecific(input);
    }

    protected void validateSpecific(DocumentInput input){
    }

    protected int analyze(String extractedText, AiScoringStrategy strategy){
       return strategy.score(extractedText, getSupportedJobType());
    }

    protected AnalysisResult buildReport(DocumentInput input, String extractedText, int score, long processingTimeMs){
        return AnalysisResult.builder().setJobId(input.jobId())
                .setSummary(buildSummary(input, extractedText,score))
                .setExtractedJson(buildExtractedJson(input, extractedText))
                .setScore(score).setProcessingTimeMs(processingTimeMs).build();
    }

    protected abstract String buildSummary(DocumentInput input, String extractedText, int score);

    protected abstract String buildExtractedJson(DocumentInput input, String extractedText);

    private void notifyProgress(BiConsumer<JobStatus, Integer> listener, JobStatus status, int progress){
        if(listener != null) listener.accept(status, progress);
    }

    protected String toJsonStringArray(List<String> items){
        if(items == null || items.isEmpty()) return "[]";
        return items.stream().map(s -> "\"" + s + "\"")
                .collect(Collectors.joining(",", "[", "]"));
    }
}
