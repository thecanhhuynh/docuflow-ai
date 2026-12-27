package com.docuflow.engine;

import com.docuflow.domain.enums.JobType;
import com.docuflow.domain.exception.InvalidDocumentException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.Arrays;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class ProcessorFactoryTest {

    private ProcessorFactory factory;

    @BeforeEach
    void setUp() {
        factory = new ProcessorFactory();
    }

    @Test
    @DisplayName("Default factory returns the exact processor subclass for each JobType")
    void getProcessor_validJobTypes_returnsCorrectInstances() {
        assertInstanceOf(CvScoringProcessor.class, factory.getProcessor(JobType.CV_SCORING));
        assertInstanceOf(ContractAuditProcessor.class, factory.getProcessor(JobType.CONTRACT_AUDIT));
        assertInstanceOf(GeneralReviewProcessor.class, factory.getProcessor(JobType.GENERAL_REVIEW));
    }

    @Test
    @DisplayName("supports() returns true for all default JobTypes and false for null")
    void supports_returnsExpectedResults() {
        assertTrue(factory.supports(JobType.CV_SCORING));
        assertTrue(factory.supports(JobType.CONTRACT_AUDIT));
        assertTrue(factory.supports(JobType.GENERAL_REVIEW));
        assertFalse(factory.supports(null));
    }

    @Test
    @DisplayName("getProcessor(null) throws InvalidDocumentException")
    void getProcessor_nullJobType_throwsInvalidDocumentException() {
        InvalidDocumentException ex = assertThrows(
                InvalidDocumentException.class,
                () -> factory.getProcessor(null)
        );
        assertEquals("INVALID_DOCUMENT", ex.getErrorCode());
    }

    @Test
    @DisplayName("Custom factory throws InvalidDocumentException for unregistered JobType")
    void getProcessor_unregisteredJobType_throwsInvalidDocumentException() {
        ProcessorFactory cvOnlyFactory = new ProcessorFactory(List.of(new CvScoringProcessor()));

        assertTrue(cvOnlyFactory.supports(JobType.CV_SCORING));
        assertFalse(cvOnlyFactory.supports(JobType.GENERAL_REVIEW));
        assertThrows(InvalidDocumentException.class, () -> cvOnlyFactory.getProcessor(JobType.GENERAL_REVIEW));
    }

    @Test
    @DisplayName("Constructor rejects null or empty processor list")
    void constructor_nullOrEmptyList_throwsIllegalArgumentException() {
        assertThrows(IllegalArgumentException.class, () -> new ProcessorFactory(null));
        assertThrows(IllegalArgumentException.class, () -> new ProcessorFactory(List.of()));
    }

    @Test
    @DisplayName("Constructor rejects null processor element in list")
    void constructor_nullElement_throwsIllegalArgumentException() {
        List<AbstractAiProcessor> listWithNull = Arrays.asList(new CvScoringProcessor(), null);

        assertThrows(IllegalArgumentException.class, () -> new ProcessorFactory(listWithNull));
    }

    @Test
    @DisplayName("Constructor rejects duplicate processors for the same JobType")
    void constructor_duplicateJobType_throwsIllegalArgumentException() {
        List<AbstractAiProcessor> duplicates = List.of(new CvScoringProcessor(), new CvScoringProcessor());

        assertThrows(IllegalArgumentException.class, () -> new ProcessorFactory(duplicates));
    }
}
