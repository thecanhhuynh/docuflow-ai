package com.docuflow.engine;

import com.docuflow.domain.enums.JobStatus;
import com.docuflow.domain.enums.JobType;
import com.docuflow.domain.enums.UserTier;
import com.docuflow.domain.exception.InvalidDocumentException;
import com.docuflow.engine.model.AnalysisResult;
import com.docuflow.engine.model.DocumentInput;
import com.docuflow.engine.strategy.FastRuleStrategy;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class AiProcessorTest {

    private FastRuleStrategy strategy;
    private CvScoringProcessor cvProcessor;
    private ContractAuditProcessor contractProcessor;
    private GeneralReviewProcessor generalReviewProcessor;

    @BeforeEach
    void setUp() {
        strategy = new FastRuleStrategy();
        cvProcessor = new CvScoringProcessor();
        contractProcessor = new ContractAuditProcessor();
        generalReviewProcessor = new GeneralReviewProcessor();
    }

    @Test
    @DisplayName("Null strategy throws IllegalArgumentException")
    void process_nullStrategy_throwsIllegalArgumentException() {
        DocumentInput input = new DocumentInput(
                "job-1", "resume.pdf", "Experienced Java Spring Boot developer with SQL and Docker",
                JobType.CV_SCORING, UserTier.FREE
        );

        assertThrows(IllegalArgumentException.class, () -> cvProcessor.process(input, null));
    }

    @Test
    @DisplayName("Null input throws InvalidDocumentException with INVALID_DOCUMENT code")
    void process_nullInput_throwsInvalidDocumentException() {
        InvalidDocumentException ex = assertThrows(
                InvalidDocumentException.class,
                () -> cvProcessor.process(null, strategy)
        );
        assertEquals("INVALID_DOCUMENT", ex.getErrorCode());
    }

    @Test
    @DisplayName("Unsupported file extension throws InvalidDocumentException")
    void process_unsupportedExtension_throwsInvalidDocumentException() {
        DocumentInput input = new DocumentInput(
                "job-2", "malware.exe", "Experienced Java Spring Boot developer with SQL and Docker",
                JobType.CV_SCORING, UserTier.FREE
        );

        assertThrows(InvalidDocumentException.class, () -> cvProcessor.process(input, strategy));
    }

    @Test
    @DisplayName("File name exceeding 255 characters throws InvalidDocumentException")
    void process_fileNameTooLong_throwsInvalidDocumentException() {
        String longFileName = "a".repeat(252) + ".pdf";
        DocumentInput input = new DocumentInput(
                "job-3", longFileName, "Experienced Java Spring Boot developer with SQL and Docker",
                JobType.CV_SCORING, UserTier.FREE
        );

        assertThrows(InvalidDocumentException.class, () -> cvProcessor.process(input, strategy));
    }

    @Test
    @DisplayName("Content shorter than 20 characters throws InvalidDocumentException")
    void process_contentTooShort_throwsInvalidDocumentException() {
        DocumentInput input = new DocumentInput(
                "job-4", "resume.pdf", "Java developer",
                JobType.CV_SCORING, UserTier.FREE
        );

        assertThrows(InvalidDocumentException.class, () -> cvProcessor.process(input, strategy));
    }

    @Test
    @DisplayName("Mismatched JobType throws InvalidDocumentException")
    void process_mismatchedJobType_throwsInvalidDocumentException() {
        DocumentInput input = new DocumentInput(
                "job-5", "contract.docx", "This contract defines party, payment, term, confidentiality and signature.",
                JobType.CONTRACT_AUDIT, UserTier.PRO
        );

        assertThrows(InvalidDocumentException.class, () -> cvProcessor.process(input, strategy));
    }

    @Test
    @DisplayName("Template Method executes 4 steps in exact progress order")
    void process_progressListener_receivesExactOrder() {
        DocumentInput input = new DocumentInput(
                "job-6", "resume.pdf", "Senior Java Spring SQL Docker React engineer",
                JobType.CV_SCORING, UserTier.PRO
        );
        List<String> events = new ArrayList<>();

        cvProcessor.process(input, strategy,
                (JobStatus status, Integer progress) -> events.add(status + ":" + progress));

        assertEquals(
                List.of("QUEUED:10", "EXTRACTING:30", "ANALYZING:70", "COMPLETED:100"),
                events
        );
    }

    @Test
    @DisplayName("CvScoringProcessor extracts normalized text, scores skills and builds report")
    void cvProcessor_validInput_returnsExpectedReport() {
        DocumentInput input = new DocumentInput(
                "job-cv-1", "resume.PDF", "   Java   Spring\n\nSQL   Docker   React   ",
                JobType.CV_SCORING, UserTier.PRO
        );

        AnalysisResult result = cvProcessor.process(input, strategy);

        assertEquals("job-cv-1", result.getJobId());
        assertEquals(90, result.getScore()); // 30 + 5 * 12
        assertTrue(result.getSummary().contains("Strong candidate"));
        assertTrue(result.getSummary().contains("Matched 5 skill(s)"));
        assertTrue(result.getExtractedJson().contains("\"jobType\":\"CV_SCORING\""));
        assertTrue(result.getExtractedJson().contains("\"matchedSkills\":[\"java\",\"spring\",\"sql\",\"docker\",\"react\"]"));
        assertTrue(result.getExtractedJson().contains("\"wordCount\":5"));
        assertTrue(result.getProcessingTimeMs() >= 0);
    }

    @Test
    @DisplayName("ContractAuditProcessor detects missing clauses and risk keywords")
    void contractProcessor_validInput_returnsExpectedReport() {
        DocumentInput input = new DocumentInput(
                "job-ct-1", "nda.docx",
                "Agreement between party A and B with payment, term, confidentiality and penalty clause.",
                JobType.CONTRACT_AUDIT, UserTier.PRO
        );

        AnalysisResult result = contractProcessor.process(input, strategy);

        assertEquals("job-ct-1", result.getJobId());
        assertEquals(73, result.getScore()); // 100 - 1*12 (signature) - 1*15 (penalty)
        assertTrue(result.getSummary().contains("MEDIUM risk"));
        assertTrue(result.getSummary().contains("Missing 1 clause(s)"));
        assertTrue(result.getSummary().contains("detected 1 risk keyword(s)"));
        assertTrue(result.getExtractedJson().contains("\"jobType\":\"CONTRACT_AUDIT\""));
        assertTrue(result.getExtractedJson().contains("\"missingClauses\":[\"signature\"]"));
        assertTrue(result.getExtractedJson().contains("\"riskKeywords\":[\"penalty\"]"));
    }

    @Test
    @DisplayName("GeneralReviewProcessor detects fields and computes completeness percent")
    void generalReviewProcessor_validInput_returnsExpectedReport() {
        DocumentInput input = new DocumentInput(
                "job-inv-1", "inv_001.txt",
                "Invoice #1024 on date 2026-12-01 for item Laptop with total $1500.",
                JobType.GENERAL_REVIEW, UserTier.FREE
        );

        AnalysisResult result = generalReviewProcessor.process(input, strategy);

        assertEquals("job-inv-1", result.getJobId());
        assertEquals(80, result.getScore()); // 4 * 20
        assertTrue(result.getSummary().contains("4/5"));
        assertTrue(result.getSummary().contains("80% complete"));
        assertTrue(result.getExtractedJson().contains("\"jobType\":\"GENERAL_REVIEW\""));
        assertTrue(result.getExtractedJson().contains("\"missingFields\":[\"vat\"]"));
        assertTrue(result.getExtractedJson().contains("\"completenessPercent\":80"));
    }
}
