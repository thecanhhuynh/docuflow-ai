package com.docuflow.service;

import com.docuflow.cache.EtaCalculator;
import com.docuflow.cache.InMemoryJobTracker;
import com.docuflow.cache.JobStatsCalculator;
import com.docuflow.domain.enums.JobStatus;
import com.docuflow.domain.enums.JobType;
import com.docuflow.domain.enums.UserTier;
import com.docuflow.domain.exception.InvalidDocumentException;
import com.docuflow.domain.exception.QuotaExceededException;
import com.docuflow.domain.exception.ResourceNotFoundException;
import com.docuflow.domain.exception.TooManyConcurrentJobsException;
import com.docuflow.dto.CreateJobRequest;
import com.docuflow.dto.JobQueueMessage;
import com.docuflow.dto.JobResponse;
import com.docuflow.dto.JobStatsResponse;
import com.docuflow.engine.AbstractAiProcessor;
import com.docuflow.engine.ProcessorFactory;
import com.docuflow.engine.model.AnalysisResult;
import com.docuflow.engine.model.DocumentInput;
import com.docuflow.engine.strategy.AiScoringStrategy;
import com.docuflow.messaging.JobQueueProducer;
import com.docuflow.pojo.AiJobs;
import com.docuflow.pojo.JobReports;
import com.docuflow.pojo.Users;
import com.docuflow.repository.AiJobsRepository;
import com.docuflow.repository.JobReportsRepository;
import com.docuflow.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InOrder;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.security.access.AccessDeniedException;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class JobServiceTest {

    @Mock
    private AiJobsRepository aiJobsRepository;
    @Mock
    private JobReportsRepository jobReportsRepository;
    @Mock
    private UserRepository userRepository;
    @Mock
    private ProcessorFactory processorFactory;
    @Mock
    private AiScoringStrategy aiScoringStrategy;
    @Mock
    private EtaCalculator etaCalculator;
    @Mock
    private InMemoryJobTracker jobTracker;
    @Mock
    private JobStatsCalculator statsCalculator;
    @Mock
    private AbstractAiProcessor mockProcessor;
    @Mock
    private JobProgressPublisher progressPublisher;
    @Mock
    private JobQueueProducer jobQueueProducer;
    @Mock
    private DocumentTextExtractor documentTextExtractor;

    private JobService jobService;

    @BeforeEach
    void setUp() {
        jobService = new JobService(
                aiJobsRepository,
                jobReportsRepository,
                userRepository,
                processorFactory,
                aiScoringStrategy,
                etaCalculator,
                jobTracker,
                statsCalculator,
                5,
                100,
                progressPublisher,
                jobQueueProducer,
                documentTextExtractor
        );
    }

    private Users createUser(Long id, UserTier tier, int quotaUsed, LocalDate resetDate) {
        Users user = new Users();
        user.setId(id);
        user.setEmail("test@docuflow.ai");
        user.setFullName("Test User");
        user.setTier(tier);
        user.setDailyQuotaUsed(quotaUsed);
        user.setQuotaResetDate(resetDate);
        return user;
    }

    private CreateJobRequest sampleRequest() {
        return new CreateJobRequest(
                "resume.pdf",
                "Java Spring Boot developer with 3 years experience in backend",
                JobType.CV_SCORING
        );
    }

    private AnalysisResult sampleResult() {
        return AnalysisResult.builder()
                .setScore(85)
                .setSummary("Strong Java backend profile")
                .setExtractedJson("{\"skills\":[\"Java\",\"Spring Boot\"]}")
                .setProcessingTimeMs(150L)
                .build();
    }

    @Test
    void createJobSync_Success_ShouldSaveJobReportAndUpdateQuota() {
        Users user = createUser(1L, UserTier.FREE, 2, LocalDate.now());
        when(userRepository.findById(1L)).thenReturn(Optional.of(user));
        when(processorFactory.getProcessor(JobType.CV_SCORING)).thenReturn(mockProcessor);
        when(mockProcessor.process(any(DocumentInput.class), eq(aiScoringStrategy), any()))
                .thenReturn(sampleResult());

        JobResponse response = jobService.createJobSync(1L, sampleRequest());

        assertNotNull(response.id());
        assertEquals("resume.pdf", response.fileName());
        assertEquals(JobType.CV_SCORING, response.jobType());
        assertEquals(JobStatus.COMPLETED, response.status());
        assertEquals(100, response.progress());
        assertEquals(150L, response.processingTimeMs());
        assertNotNull(response.report());
        assertEquals(85, response.report().score());
        assertEquals("Strong Java backend profile", response.report().summary());
        assertEquals(3, user.getDailyQuotaUsed());

        verify(userRepository).save(user);
        verify(aiJobsRepository, times(2)).save(any(AiJobs.class));
        verify(jobReportsRepository).save(any(JobReports.class));
        verify(etaCalculator).record(150L);
        verify(jobTracker).updateProgress(response.id(), 0);
        verify(jobTracker).remove(response.id());
        verify(progressPublisher).publishProgress(1L, response.id(), JobStatus.QUEUED, 0);
        verify(progressPublisher).publishCompleted(1L, response.id(), 85, "Strong Java backend profile");
    }

    @Test
    void createJobSync_NewDay_ShouldResetQuotaBeforeIncrement() {
        Users user = createUser(1L, UserTier.FREE, 5, LocalDate.now().minusDays(1));
        when(userRepository.findById(1L)).thenReturn(Optional.of(user));
        when(processorFactory.getProcessor(JobType.CV_SCORING)).thenReturn(mockProcessor);
        when(mockProcessor.process(any(DocumentInput.class), eq(aiScoringStrategy), any()))
                .thenReturn(sampleResult());

        JobResponse response = jobService.createJobSync(1L, sampleRequest());

        assertEquals(JobStatus.COMPLETED, response.status());
        assertEquals(1, user.getDailyQuotaUsed());
        assertEquals(LocalDate.now(), user.getQuotaResetDate());
        verify(userRepository).save(user);
    }

    @Test
    void createJobSync_ProUserWithHighQuota_ShouldAllowUpToProLimit() {
        Users proUser = createUser(2L, UserTier.PRO, 50, LocalDate.now());
        when(userRepository.findById(2L)).thenReturn(Optional.of(proUser));
        when(processorFactory.getProcessor(JobType.CV_SCORING)).thenReturn(mockProcessor);
        when(mockProcessor.process(any(DocumentInput.class), eq(aiScoringStrategy), any()))
                .thenReturn(sampleResult());

        JobResponse response = jobService.createJobSync(2L, sampleRequest());

        assertEquals(JobStatus.COMPLETED, response.status());
        assertEquals(51, proUser.getDailyQuotaUsed());
    }

    @Test
    void createJobSync_QuotaExceeded_ShouldThrowAndNotSaveJob() {
        Users user = createUser(1L, UserTier.FREE, 5, LocalDate.now(JobService.VN_ZONE));
        when(userRepository.findById(1L)).thenReturn(Optional.of(user));

        assertThrows(QuotaExceededException.class, () -> jobService.createJobSync(1L, sampleRequest()));

        verify(userRepository, never()).save(any());
        verify(aiJobsRepository, never()).save(any());
        verifyNoInteractions(jobReportsRepository, processorFactory, etaCalculator);
    }

    @Test
    void createJobSync_UserNotFound_ShouldThrowResourceNotFound() {
        when(userRepository.findById(99L)).thenReturn(Optional.empty());

        assertThrows(ResourceNotFoundException.class, () -> jobService.createJobSync(99L, sampleRequest()));

        verifyNoInteractions(aiJobsRepository, jobReportsRepository, processorFactory);
    }

    @Test
    void getJobByUserId_WithoutStatus_ShouldQueryAllJobsForUser() {
        Pageable pageable = PageRequest.of(0, 10);
        AiJobs job = new AiJobs();
        job.setId("job-1");
        job.setFileName("cv.pdf");
        job.setJobType(JobType.CV_SCORING);
        job.setStatus(JobStatus.COMPLETED);
        job.setProgress(100);
        job.setCreatedAt(Instant.now());

        when(aiJobsRepository.findByUserIdOrderByCreatedAtDesc(1L, pageable))
                .thenReturn(new PageImpl<>(List.of(job)));

        Page<JobResponse> page = jobService.getJobByUserId(1L, null, pageable);

        assertEquals(1, page.getTotalElements());
        assertEquals("job-1", page.getContent().getFirst().id());
        verify(aiJobsRepository).findByUserIdOrderByCreatedAtDesc(1L, pageable);
        verify(aiJobsRepository, never()).findByUserIdAndStatusOrderByCreatedAtDesc(any(), any(), any());
    }

    @Test
    void getJobByUserId_WithStatus_ShouldFilterByStatus() {
        Pageable pageable = PageRequest.of(0, 10);
        when(aiJobsRepository.findByUserIdAndStatusOrderByCreatedAtDesc(1L, JobStatus.COMPLETED, pageable))
                .thenReturn(Page.empty(pageable));

        Page<JobResponse> page = jobService.getJobByUserId(1L, JobStatus.COMPLETED, pageable);

        assertEquals(0, page.getTotalElements());
        verify(aiJobsRepository).findByUserIdAndStatusOrderByCreatedAtDesc(1L, JobStatus.COMPLETED, pageable);
        verify(aiJobsRepository, never()).findByUserIdOrderByCreatedAtDesc(any(), any());
    }

    @Test
    void getJobById_OwnerAccess_ShouldReturnJobResponse() {
        Users owner = createUser(1L, UserTier.FREE, 0, LocalDate.now());
        AiJobs job = new AiJobs();
        job.setId("job-123");
        job.setUser(owner);
        job.setFileName("contract.pdf");
        job.setJobType(JobType.CONTRACT_AUDIT);
        job.setStatus(JobStatus.COMPLETED);
        job.setProgress(100);
        when(aiJobsRepository.findById("job-123")).thenReturn(Optional.of(job));

        JobResponse response = jobService.getJobById("job-123", 1L, false);

        assertEquals("job-123", response.id());
        assertEquals("contract.pdf", response.fileName());
    }

    @Test
    void getJobById_DifferentUserNotAdmin_ShouldThrowAccessDenied() {
        Users owner = createUser(1L, UserTier.FREE, 0, LocalDate.now());
        AiJobs job = new AiJobs();
        job.setId("job-123");
        job.setUser(owner);
        when(aiJobsRepository.findById("job-123")).thenReturn(Optional.of(job));

        assertThrows(AccessDeniedException.class, () -> jobService.getJobById("job-123", 2L, false));
    }

    @Test
    void getJobById_AdminAccessingOtherUserJob_ShouldReturnJobResponse() {
        Users owner = createUser(1L, UserTier.FREE, 0, LocalDate.now());
        AiJobs job = new AiJobs();
        job.setId("job-123");
        job.setUser(owner);
        job.setFileName("contract.pdf");
        job.setJobType(JobType.CONTRACT_AUDIT);
        job.setStatus(JobStatus.COMPLETED);
        job.setProgress(100);
        when(aiJobsRepository.findById("job-123")).thenReturn(Optional.of(job));

        JobResponse response = jobService.getJobById("job-123", 999L, true);

        assertEquals("job-123", response.id());
    }

    @Test
    void getJobById_NotFound_ShouldThrowResourceNotFound() {
        when(aiJobsRepository.findById("missing")).thenReturn(Optional.empty());

        assertThrows(ResourceNotFoundException.class, () -> jobService.getJobById("missing", 1L, false));
    }

    @Test
    void deleteJob_OwnerAccess_ShouldDeleteAndRemoveFromTracker() {
        Users owner = createUser(1L, UserTier.FREE, 0, LocalDate.now());
        AiJobs job = new AiJobs();
        job.setId("job-del");
        job.setUser(owner);
        when(aiJobsRepository.findById("job-del")).thenReturn(Optional.of(job));

        jobService.deleteJob("job-del", 1L, false);

        verify(aiJobsRepository).delete(job);
        verify(jobTracker).remove("job-del");
    }

    @Test
    void deleteJob_DifferentUserNotAdmin_ShouldThrowAccessDeniedAndNotDelete() {
        Users owner = createUser(1L, UserTier.FREE, 0, LocalDate.now());
        AiJobs job = new AiJobs();
        job.setId("job-del");
        job.setUser(owner);
        when(aiJobsRepository.findById("job-del")).thenReturn(Optional.of(job));

        assertThrows(AccessDeniedException.class, () -> jobService.deleteJob("job-del", 2L, false));

        verify(aiJobsRepository, never()).delete(any());
        verifyNoInteractions(jobTracker);
    }

    @Test
    void deleteJob_AdminDeletingOtherUserJob_ShouldSucceed() {
        Users owner = createUser(1L, UserTier.FREE, 0, LocalDate.now());
        AiJobs job = new AiJobs();
        job.setId("job-del");
        job.setUser(owner);
        when(aiJobsRepository.findById("job-del")).thenReturn(Optional.of(job));

        jobService.deleteJob("job-del", 999L, true);

        verify(aiJobsRepository).delete(job);
        verify(jobTracker).remove("job-del");
    }

    @Test
    void deleteJob_NotFound_ShouldThrowResourceNotFound() {
        when(aiJobsRepository.findById("missing")).thenReturn(Optional.empty());

        assertThrows(ResourceNotFoundException.class, () -> jobService.deleteJob("missing", 1L, false));

        verify(aiJobsRepository, never()).delete(any());
        verifyNoInteractions(jobTracker);
    }

    @Test
    void getAllJobs_ShouldReturnMappedPageOfJobResponses() {
        Pageable pageable = PageRequest.of(0, 20);
        AiJobs job = new AiJobs();
        job.setId("job-admin-1");
        job.setFileName("invoice.txt");
        job.setJobType(JobType.GENERAL_REVIEW);
        job.setStatus(JobStatus.COMPLETED);
        job.setProgress(100);
        when(aiJobsRepository.findAllWithReport(pageable)).thenReturn(new PageImpl<>(List.of(job)));

        Page<JobResponse> page = jobService.getAllJobs(pageable);

        assertEquals(1, page.getTotalElements());
        assertEquals("job-admin-1", page.getContent().getFirst().id());
        verify(aiJobsRepository).findAllWithReport(pageable);
    }

    @Test
    void getStatsByUser_ShouldDelegateToCalculators() {
        AiJobs job = new AiJobs();
        job.setJobType(JobType.CV_SCORING);
        job.setProcessingTimeMs(200L);

        JobReports report = new JobReports();
        report.setJob(job);
        report.setScore(90);

        when(jobReportsRepository.findByJobUserId(1L)).thenReturn(List.of(report));
        when(statsCalculator.countByJobType(anyList())).thenReturn(Map.of(JobType.CV_SCORING, 1L));
        when(statsCalculator.averageScoreByJobType(anyList())).thenReturn(Map.of(JobType.CV_SCORING, 90.0));
        when(statsCalculator.overallAverageScore(anyList())).thenReturn(90.0);
        when(etaCalculator.getEstimatedTimeMs()).thenReturn(200L);

        JobStatsResponse stats = jobService.getStatsByUser(1L);

        assertEquals(1L, stats.countByJobType().get(JobType.CV_SCORING));
        assertEquals(90.0, stats.averageScoreByJobType().get(JobType.CV_SCORING));
        assertEquals(90.0, stats.overallAverageScore());
        assertEquals(200L, stats.estimatedTimeMs());
    }

    @Test
    void createJobAsync_Success_ShouldSaveQueuedJobBeforePublishingMessage() {
        Users user = createUser(1L, UserTier.PRO, 3, LocalDate.now());
        when(userRepository.findById(1L)).thenReturn(Optional.of(user));

        JobResponse response = jobService.createJobAsync(1L, sampleRequest());

        assertNotNull(response.id());
        assertEquals("resume.pdf", response.fileName());
        assertEquals(JobType.CV_SCORING, response.jobType());
        assertEquals(JobStatus.QUEUED, response.status());
        assertEquals(0, response.progress());
        assertNull(response.report());
        assertEquals(4, user.getDailyQuotaUsed());

        ArgumentCaptor<JobQueueMessage> messageCaptor = ArgumentCaptor.forClass(JobQueueMessage.class);
        InOrder inOrder = inOrder(aiJobsRepository, jobQueueProducer);
        inOrder.verify(aiJobsRepository).save(any(AiJobs.class));
        inOrder.verify(jobQueueProducer).publish(messageCaptor.capture());

        JobQueueMessage sent = messageCaptor.getValue();
        assertEquals(response.id(), sent.jobId());
        assertEquals(1L, sent.userId());
        assertEquals("test@docuflow.ai", sent.userEmail());
        assertEquals(JobType.CV_SCORING, sent.jobType());
        assertEquals(UserTier.PRO, sent.userTier());

        verify(userRepository).save(user);
        verify(jobTracker).updateProgress(response.id(), 0);
        verify(progressPublisher).publishProgress(1L, response.id(), JobStatus.QUEUED, 0);
        verifyNoInteractions(processorFactory, jobReportsRepository, etaCalculator);
    }

    @Test
    void createJobAsync_QuotaExceeded_ShouldThrowAndNotPublishMessage() {
        Users user = createUser(1L, UserTier.FREE, 5, LocalDate.now(JobService.VN_ZONE));
        when(userRepository.findById(1L)).thenReturn(Optional.of(user));

        assertThrows(QuotaExceededException.class, () -> jobService.createJobAsync(1L, sampleRequest()));

        verify(userRepository, never()).save(any());
        verify(aiJobsRepository, never()).save(any());
        verifyNoInteractions(jobQueueProducer, processorFactory);
    }

    @Test
    void createJobAsync_FreeConcurrentLimitReached_ShouldThrowTooManyConcurrentJobs() {
        Users user = createUser(1L, UserTier.FREE, 1, LocalDate.now(JobService.VN_ZONE));
        when(userRepository.findById(1L)).thenReturn(Optional.of(user));
        when(aiJobsRepository.countByUserIdAndStatusIn(1L, JobService.ACTIVE_STATUSES)).thenReturn(2L);

        assertThrows(TooManyConcurrentJobsException.class, () -> jobService.createJobAsync(1L, sampleRequest()));

        verify(userRepository, never()).save(any());
        verifyNoInteractions(jobQueueProducer);
    }

    @Test
    void createJobAsync_ProAllowsUpTo10ConcurrentJobs_ShouldSucceed() {
        Users pro = createUser(2L, UserTier.PRO, 10, LocalDate.now(JobService.VN_ZONE));
        when(userRepository.findById(2L)).thenReturn(Optional.of(pro));
        when(aiJobsRepository.countByUserIdAndStatusIn(2L, JobService.ACTIVE_STATUSES)).thenReturn(9L);

        JobResponse res = jobService.createJobAsync(2L, sampleRequest());

        assertEquals(JobStatus.QUEUED, res.status());
        verify(jobQueueProducer).publish(any());
    }

    @Test
    void createJobAsync_FreeExceeds15000Chars_ShouldThrowInvalidDocument() {
        Users free = createUser(1L, UserTier.FREE, 0, LocalDate.now(JobService.VN_ZONE));
        when(userRepository.findById(1L)).thenReturn(Optional.of(free));
        CreateJobRequest huge = new CreateJobRequest("cv.pdf", "x".repeat(15_001), JobType.CV_SCORING);

        assertThrows(InvalidDocumentException.class, () -> jobService.createJobAsync(1L, huge));

        verify(userRepository, never()).save(any());
        verifyNoInteractions(jobQueueProducer);
    }

    @Test
    void createJobAsync_ExpiredProDowngradesToFreeAndEnforcesFreeQuota() {
        Users expiredPro = createUser(3L, UserTier.PRO, 5, LocalDate.now(JobService.VN_ZONE));
        expiredPro.setTierExpiresAt(Instant.now().minusSeconds(60));
        when(userRepository.findById(3L)).thenReturn(Optional.of(expiredPro));

        assertThrows(QuotaExceededException.class, () -> jobService.createJobAsync(3L, sampleRequest()));
        assertEquals(UserTier.FREE, expiredPro.getTier());
        assertNull(expiredPro.getTierExpiresAt());
    }

    @Test
    void refundQuotaIfSameDay_SameVnDay_ShouldDecrementQuota() {
        Users user = createUser(1L, UserTier.FREE, 3, LocalDate.now(JobService.VN_ZONE));

        jobService.refundQuotaIfSameDay(user, Instant.now());

        assertEquals(2, user.getDailyQuotaUsed());
        verify(userRepository).save(user);
    }

    @Test
    void getFailedJobs_ShouldReturnFailedJobsList() {
        AiJobs failedJob = new AiJobs();
        failedJob.setId("job-fail-1");
        failedJob.setFileName("bad.pdf");
        failedJob.setJobType(JobType.GENERAL_REVIEW);
        failedJob.setStatus(JobStatus.FAILED);
        failedJob.setProgress(70);
        failedJob.setErrorMessage("AI timeout");
        failedJob.setCreatedAt(Instant.now());

        when(aiJobsRepository.findByStatusOrderByCreatedAtDesc(JobStatus.FAILED))
                .thenReturn(List.of(failedJob));

        List<JobResponse> result = jobService.getFailedJobs();

        assertEquals(1, result.size());
        assertEquals("job-fail-1", result.getFirst().id());
        assertEquals(JobStatus.FAILED, result.getFirst().status());
        assertEquals("AI timeout", result.getFirst().errorMessage());
    }

    @Test
    void requeueFailedJob_Success_ShouldResetFieldsSaveBeforePublishAndEmitProgress() {
        Users owner = createUser(7L, UserTier.PRO, 2, LocalDate.now());
        AiJobs failedJob = new AiJobs();
        failedJob.setId("job-fail-1");
        failedJob.setUser(owner);
        failedJob.setFileName("contract.pdf");
        failedJob.setJobType(JobType.CONTRACT_AUDIT);
        failedJob.setStatus(JobStatus.FAILED);
        failedJob.setProgress(70);
        failedJob.setRetryCount(3);
        failedJob.setErrorMessage("Timeout");
        failedJob.setCompletedAt(Instant.now());

        when(aiJobsRepository.findByIdWithUser("job-fail-1")).thenReturn(Optional.of(failedJob));

        JobResponse response = jobService.requeueFailedJob("job-fail-1");

        assertEquals(JobStatus.QUEUED, response.status());
        assertEquals(0, response.progress());
        assertNull(response.errorMessage());
        assertNull(response.completedAt());
        assertEquals(0, failedJob.getRetryCount());

        ArgumentCaptor<JobQueueMessage> messageCaptor = ArgumentCaptor.forClass(JobQueueMessage.class);
        InOrder inOrder = inOrder(aiJobsRepository, jobQueueProducer);
        inOrder.verify(aiJobsRepository).save(failedJob);
        inOrder.verify(jobQueueProducer).publish(messageCaptor.capture());

        JobQueueMessage sent = messageCaptor.getValue();
        assertEquals("job-fail-1", sent.jobId());
        assertEquals(7L, sent.userId());
        assertEquals("test@docuflow.ai", sent.userEmail());
        assertEquals(JobType.CONTRACT_AUDIT, sent.jobType());
        assertEquals(UserTier.PRO, sent.userTier());

        verify(jobTracker).updateProgress("job-fail-1", 0);
        verify(progressPublisher).publishProgress(7L, "job-fail-1", JobStatus.QUEUED, 0);
    }

    @Test
    void requeueFailedJob_NotFailedStatus_ShouldThrowIllegalStateAndNotPublish() {
        Users owner = createUser(7L, UserTier.FREE, 1, LocalDate.now());
        AiJobs completedJob = new AiJobs();
        completedJob.setId("job-done-1");
        completedJob.setUser(owner);
        completedJob.setStatus(JobStatus.COMPLETED);

        when(aiJobsRepository.findByIdWithUser("job-done-1")).thenReturn(Optional.of(completedJob));

        assertThrows(IllegalStateException.class, () -> jobService.requeueFailedJob("job-done-1"));

        verify(aiJobsRepository, never()).save(any());
        verifyNoInteractions(jobQueueProducer, jobTracker, progressPublisher);
    }

    @Test
    void requeueFailedJob_NotFound_ShouldThrowResourceNotFound() {
        when(aiJobsRepository.findByIdWithUser("missing")).thenReturn(Optional.empty());

        assertThrows(ResourceNotFoundException.class, () -> jobService.requeueFailedJob("missing"));

        verifyNoInteractions(jobQueueProducer);
    }
}
