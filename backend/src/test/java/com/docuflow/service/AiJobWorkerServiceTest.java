package com.docuflow.service;

import com.docuflow.cache.EtaCalculator;
import com.docuflow.cache.InMemoryJobTracker;
import com.docuflow.domain.enums.JobStatus;
import com.docuflow.domain.enums.JobType;
import com.docuflow.domain.enums.UserTier;
import com.docuflow.dto.JobQueueMessage;
import com.docuflow.engine.AbstractAiProcessor;
import com.docuflow.engine.ProcessorFactory;
import com.docuflow.engine.model.AnalysisResult;
import com.docuflow.engine.model.DocumentInput;
import com.docuflow.engine.strategy.AiScoringStrategy;
import com.docuflow.pojo.AiJobs;
import com.docuflow.pojo.JobReports;
import com.docuflow.repository.AiJobsRepository;
import com.docuflow.repository.JobReportsRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class AiJobWorkerServiceTest {

    @Mock
    private AiJobsRepository aiJobsRepository;
    @Mock
    private JobReportsRepository jobReportsRepository;
    @Mock
    private ProcessorFactory processorFactory;
    @Mock
    private AiScoringStrategy scoringStrategy;
    @Mock
    private EtaCalculator etaCalculator;
    @Mock
    private InMemoryJobTracker jobTracker;
    @Mock
    private JobProgressPublisher progressPublisher;
    @Mock
    private AbstractAiProcessor mockProcessor;

    private AiJobWorkerService workerService;

    @BeforeEach
    void setUp() {
        workerService = new AiJobWorkerService(
                aiJobsRepository,
                jobReportsRepository,
                processorFactory,
                scoringStrategy,
                etaCalculator,
                jobTracker,
                progressPublisher
        );
    }

    private JobQueueMessage sampleMessage() {
        return new JobQueueMessage("job-1", 1L, "user@docuflow.ai", JobType.CV_SCORING, UserTier.PRO);
    }

    private AiJobs sampleQueuedJob() {
        AiJobs job = new AiJobs();
        job.setId("job-1");
        job.setFileName("resume.pdf");
        job.setRawContent("Java Spring Boot developer with 5 years experience");
        job.setJobType(JobType.CV_SCORING);
        job.setStatus(JobStatus.QUEUED);
        job.setProgress(0);
        job.setRetryCount(0);
        return job;
    }

    @Test
    void processMessage_Success_ShouldSaveReportUpdateJobAndPublishCompleted() {
        AiJobs job = sampleQueuedJob();
        AnalysisResult result = AnalysisResult.builder()
                .setScore(92)
                .setSummary("Excellent backend profile")
                .setExtractedJson("{\"skills\":[\"Java\"]}")
                .setProcessingTimeMs(240L)
                .build();

        when(aiJobsRepository.findById("job-1")).thenReturn(Optional.of(job));
        when(processorFactory.getProcessor(JobType.CV_SCORING)).thenReturn(mockProcessor);
        when(mockProcessor.process(any(DocumentInput.class), eq(scoringStrategy), any())).thenReturn(result);

        workerService.processMessage(sampleMessage());

        assertEquals(JobStatus.COMPLETED, job.getStatus());
        assertEquals(100, job.getProgress());
        assertEquals(240L, job.getProcessingTimeMs());
        assertNull(job.getErrorMessage());
        assertNotNull(job.getCompletedAt());
        assertNotNull(job.getReport());
        assertEquals(92, job.getReport().getScore());

        verify(jobReportsRepository).save(any(JobReports.class));
        verify(aiJobsRepository).save(job);
        verify(etaCalculator).record(240L);
        verify(jobTracker).remove("job-1");
        verify(progressPublisher).publishCompleted(1L, "job-1", 92, "Excellent backend profile");
    }

    @Test
    void processMessage_JobNotFound_ShouldSkipGracefully() {
        when(aiJobsRepository.findById("job-1")).thenReturn(Optional.empty());

        workerService.processMessage(sampleMessage());

        verifyNoInteractions(processorFactory, jobReportsRepository, etaCalculator, jobTracker, progressPublisher);
        verify(aiJobsRepository, never()).save(any());
    }

    @Test
    void processMessage_AlreadyCompleted_ShouldSkipIdempotently() {
        AiJobs job = sampleQueuedJob();
        job.setStatus(JobStatus.COMPLETED);
        when(aiJobsRepository.findById("job-1")).thenReturn(Optional.of(job));

        workerService.processMessage(sampleMessage());

        verifyNoInteractions(processorFactory, jobReportsRepository, etaCalculator, jobTracker, progressPublisher);
        verify(aiJobsRepository, never()).save(any());
    }

    @Test
    void processMessage_FailureBeforeMaxAttempts_ShouldIncrementRetryAndRethrow() {
        AiJobs job = sampleQueuedJob();
        job.setRetryCount(0);
        when(aiJobsRepository.findById("job-1")).thenReturn(Optional.of(job));
        when(processorFactory.getProcessor(JobType.CV_SCORING)).thenReturn(mockProcessor);
        when(mockProcessor.process(any(DocumentInput.class), eq(scoringStrategy), any()))
                .thenThrow(new RuntimeException("Transient AI error"));

        RuntimeException ex = assertThrows(RuntimeException.class,
                () -> workerService.processMessage(sampleMessage()));

        assertEquals("Transient AI error", ex.getMessage());
        assertEquals(1, job.getRetryCount());
        assertEquals("Transient AI error", job.getErrorMessage());
        assertEquals(JobStatus.QUEUED, job.getStatus());
        assertNull(job.getCompletedAt());

        verify(aiJobsRepository).save(job);
        verify(jobTracker, never()).remove(any());
        verify(progressPublisher, never()).publishFailed(any(), any(), any());
    }

    @Test
    void processMessage_FailureAtMaxAttempts_ShouldMarkFailedPublishEventAndRethrowForDlq() {
        AiJobs job = sampleQueuedJob();
        job.setRetryCount(2);
        when(aiJobsRepository.findById("job-1")).thenReturn(Optional.of(job));
        when(processorFactory.getProcessor(JobType.CV_SCORING)).thenReturn(mockProcessor);
        when(mockProcessor.process(any(DocumentInput.class), eq(scoringStrategy), any()))
                .thenThrow(new RuntimeException("Permanent AI failure"));

        RuntimeException ex = assertThrows(RuntimeException.class,
                () -> workerService.processMessage(sampleMessage()));

        assertEquals("Permanent AI failure", ex.getMessage());
        assertEquals(3, job.getRetryCount());
        assertEquals("Permanent AI failure", job.getErrorMessage());
        assertEquals(JobStatus.FAILED, job.getStatus());
        assertNotNull(job.getCompletedAt());

        verify(aiJobsRepository).save(job);
        verify(jobTracker).remove("job-1");
        verify(progressPublisher).publishFailed(1L, "job-1", "Permanent AI failure");
    }
}
