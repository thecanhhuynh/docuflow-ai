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
import com.docuflow.dto.*;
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
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Service
public class JobService {
    public static final ZoneId VN_ZONE = ZoneId.of("Asia/Ho_Chi_Minh");
    public static final List<JobStatus> ACTIVE_STATUSES = List.of(
            JobStatus.QUEUED, JobStatus.EXTRACTING, JobStatus.ANALYZING
    );
    private static final int FREE_MAX_CONCURRENT = 2;
    private static final int PRO_MAX_CONCURRENT = 10;
    private static final int FREE_MAX_INPUT_CHARS = 15_000;
    private static final int PRO_MAX_INPUT_CHARS = 50_000;
    private static final int MAX_REFERENCE_CONTEXT_CHARS = 20_000;

    private final AiJobsRepository aiJobsRepository;
    private final JobReportsRepository jobReportsRepository;
    private final UserRepository userRepository;
    private final ProcessorFactory processorFactory;
    private final AiScoringStrategy aiScoringStrategy;
    private final EtaCalculator etaCalculator;
    private final InMemoryJobTracker jobTracker;
    private final JobStatsCalculator statsCalculator;
    private final int freeDailyLimit;
    private final int proDailyLimit;
    private final JobProgressPublisher progressPublisher;
    private final JobQueueProducer jobQueueProducer;
    private final DocumentTextExtractor documentTextExtractor;

    public JobService(
            AiJobsRepository aiJobsRepository,
            JobReportsRepository jobReportsRepository,
            UserRepository userRepository,
            ProcessorFactory processorFactory,
            AiScoringStrategy aiScoringStrategy,
            EtaCalculator etaCalculator,
            InMemoryJobTracker jobTracker,
            JobStatsCalculator statsCalculator,
            @Value("${app.quota.free-daily-limit:5}") int freeDailyLimit,
            @Value("${app.quota.pro-daily-limit:100}") int proDailyLimit,
            JobProgressPublisher progressPublisher,
            JobQueueProducer jobQueueProducer,
            DocumentTextExtractor documentTextExtractor) {
        this.aiJobsRepository = aiJobsRepository;
        this.jobReportsRepository = jobReportsRepository;
        this.userRepository = userRepository;
        this.processorFactory = processorFactory;
        this.aiScoringStrategy = aiScoringStrategy;
        this.etaCalculator = etaCalculator;
        this.jobTracker = jobTracker;
        this.statsCalculator = statsCalculator;
        this.freeDailyLimit = freeDailyLimit;
        this.proDailyLimit = proDailyLimit;
        this.progressPublisher = progressPublisher;
        this.jobQueueProducer = jobQueueProducer;
        this.documentTextExtractor = documentTextExtractor;
    }

    private void verifyOwnership(AiJobs job, Long requestId, boolean isAdmin){
        if (isAdmin)
            return;
        if (job.getUser() == null || !job.getUser().getId().equals(requestId)){
            throw new AccessDeniedException("You do not have permission to access this job");
        }
    }

    private void normalizeUserTierAndQuota(Users user) {
        if (user.getTier() == UserTier.PRO
                && user.getTierExpiresAt() != null
                && user.getTierExpiresAt().isBefore(Instant.now())) {
            user.setTier(UserTier.FREE);
            user.setTierExpiresAt(null);
        }
        LocalDate todayVn = LocalDate.now(VN_ZONE);
        if (user.getQuotaResetDate() == null || !user.getQuotaResetDate().equals(todayVn)) {
            user.setDailyQuotaUsed(0);
            user.setQuotaResetDate(todayVn);
        }
    }

    public void refundQuotaIfSameDay(Users user, Instant jobCreatedAt) {
        if (user == null || jobCreatedAt == null) {
            return;
        }
        LocalDate todayVn = LocalDate.now(VN_ZONE);
        LocalDate jobDateVn = jobCreatedAt.atZone(VN_ZONE).toLocalDate();
        if (jobDateVn.equals(todayVn)
                && todayVn.equals(user.getQuotaResetDate())
                && user.getDailyQuotaUsed() != null
                && user.getDailyQuotaUsed() > 0) {
            user.setDailyQuotaUsed(user.getDailyQuotaUsed() - 1);
            this.userRepository.save(user);
        }
    }

    public CreateJobRequest prepareUploadRequest(
            Long userId,
            MultipartFile file,
            JobType jobType,
            String referenceContext) {
        if (jobType == null) {
            throw new InvalidDocumentException("Vui lòng chọn loại phân tích tài liệu");
        }
        if (referenceContext != null && referenceContext.length() > MAX_REFERENCE_CONTEXT_CHARS) {
            throw new InvalidDocumentException(
                    "Ngữ cảnh bổ sung không được vượt quá " + MAX_REFERENCE_CONTEXT_CHARS + " ký tự"
            );
        }
        Users user = this.userRepository.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("User not found with id: " + userId));
        normalizeUserTierAndQuota(user);

        String extractedText = this.documentTextExtractor.extractText(file, user.getTier());
        String fileName = file.getOriginalFilename() != null ? file.getOriginalFilename().trim() : "document.txt";
        return new CreateJobRequest(fileName, extractedText, jobType, referenceContext);
    }

    private AiJobs createQueuedJob(Long userId, CreateJobRequest request) {
        Users user = this.userRepository.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("User not found with id: " + userId));

        normalizeUserTierAndQuota(user);

        int maxInputChars = user.getTier() == UserTier.PRO ? PRO_MAX_INPUT_CHARS : FREE_MAX_INPUT_CHARS;
        if (request.rawContent() == null || request.rawContent().trim().length() < 20) {
            throw new InvalidDocumentException("Nội dung tài liệu phải có tối thiểu 20 ký tự");
        }
        if (request.rawContent().length() > maxInputChars) {
            throw new InvalidDocumentException(
                    "Nội dung vượt quá giới hạn " + maxInputChars + " ký tự của gói " + user.getTier().name()
            );
        }
        if (request.referenceContext() != null && request.referenceContext().length() > MAX_REFERENCE_CONTEXT_CHARS) {
            throw new InvalidDocumentException(
                    "Ngữ cảnh bổ sung không được vượt quá " + MAX_REFERENCE_CONTEXT_CHARS + " ký tự"
            );
        }

        int maxConcurrent = user.getTier() == UserTier.PRO ? PRO_MAX_CONCURRENT : FREE_MAX_CONCURRENT;
        long activeCount = this.aiJobsRepository.countByUserIdAndStatusIn(userId, ACTIVE_STATUSES);
        if (activeCount >= maxConcurrent) {
            throw new TooManyConcurrentJobsException(
                    "Bạn đang có tối đa " + maxConcurrent + " tài liệu đang xử lý đồng thời. Vui lòng chờ hoàn tất."
            );
        }

        int limit = user.getTier() == UserTier.PRO ? proDailyLimit : freeDailyLimit;
        if (user.getDailyQuotaUsed() >= limit) {
            throw new QuotaExceededException("Daily quota exceeded (" + limit + " jobs/day)");
        }

        user.setDailyQuotaUsed(user.getDailyQuotaUsed() + 1);
        this.userRepository.save(user);

        AiJobs job = new AiJobs();
        job.setId(UUID.randomUUID().toString());
        job.setUser(user);
        job.setFileName(request.fileName());
        job.setRawContent(request.rawContent());
        job.setJobType(request.jobType());
        job.setStatus(JobStatus.QUEUED);
        job.setProgress(0);
        job.setCreatedAt(Instant.now());
        job.setReferenceContext(request.referenceContext());

        this.aiJobsRepository.save(job);
        this.jobTracker.updateProgress(job.getId(), 0);
        this.progressPublisher.publishProgress(userId, job.getId(), JobStatus.QUEUED, 0);
        return job;
    }

    @Transactional
    public JobResponse createJobSync(Long userId, CreateJobRequest request){
        AiJobs job = createQueuedJob(userId, request);
        Users user = job.getUser();

        AbstractAiProcessor processor = processorFactory.getProcessor(request.jobType());

        DocumentInput input = new DocumentInput(job.getId(), job.getFileName(),
                job.getRawContent(), job.getJobType(), user.getTier(), job.getReferenceContext());

        AnalysisResult result = processor.process(input, aiScoringStrategy,
                (status, progress) -> {
                    jobTracker.updateProgress(job.getId(), progress);
                    progressPublisher.publishProgress(userId, job.getId(), status, progress);
                });
        //=====
        job.setStatus(JobStatus.COMPLETED);
        job.setProgress(100);
        job.setProcessingTimeMs(result.getProcessingTimeMs());
        job.setCompletedAt(Instant.now());
        JobReports report = new JobReports();
        report.setJob(job);
        report.setScore(result.getScore());
        report.setSummary(result.getSummary());
        report.setExtractedJson(result.getExtractedJson());
        report.setCreatedAt(Instant.now());

        job.setReport(report);
        this.jobReportsRepository.save(report);
        this.aiJobsRepository.save(job);

        this.etaCalculator.record(result.getProcessingTimeMs());
        this.jobTracker.remove(job.getId());
        this.progressPublisher.publishCompleted(userId, job.getId(), result.getScore(), result.getSummary());
        return toJobResponse(job);
    }

    @Transactional
    public void deleteJob(String jobId, Long requestId, boolean isAdmin) {
        AiJobs job = this.aiJobsRepository.findById(jobId)
                .orElseThrow(() -> new ResourceNotFoundException("Job not found with id: " + jobId));
        verifyOwnership(job, requestId, isAdmin);
        this.aiJobsRepository.delete(job);
        this.jobTracker.remove(jobId);
    }

    @Transactional(readOnly = true)
    public Page<JobResponse> getJobByUserId(Long userId, JobStatus status, Pageable pageable){
        if (status != null)
            return this.aiJobsRepository.findByUserIdAndStatusOrderByCreatedAtDesc(userId, status, pageable).map(this::toJobResponse);
        else
            return this.aiJobsRepository.findByUserIdOrderByCreatedAtDesc(userId, pageable).map(this::toJobResponse);
    }

    @Transactional(readOnly = true)
    public JobResponse getJobById(String jobId, Long requestId, boolean isAdmin){
        AiJobs job = this.aiJobsRepository.findById(jobId)
                .orElseThrow(() -> new ResourceNotFoundException("Job not found with id: " + jobId));
        verifyOwnership(job, requestId, isAdmin);
        return toJobResponse(job);
    }

    @Transactional(readOnly = true)
    public Page<JobResponse> getAllJobs(Pageable pageable){
        return this.aiJobsRepository.findAllWithReport(pageable).map(this::toJobResponse);
    }

    @Transactional(readOnly = true)
    public JobStatsResponse getStatsByUser(Long userId){
        List<JobReports> reports = this.jobReportsRepository.findByJobUserId(userId);

        List<JobStatsCalculator.JobMetric> metrics = reports.stream()
                .map(r -> new JobStatsCalculator.JobMetric(
                        r.getJob().getJobType(), r.getScore(),
                        r.getJob().getProcessingTimeMs() != null ? r.getJob().getProcessingTimeMs() : 0L
                )).toList();

        return new JobStatsResponse(this.statsCalculator.countByJobType(metrics),
                this.statsCalculator.averageScoreByJobType(metrics),
                this.statsCalculator.overallAverageScore(metrics),
                this.etaCalculator.getEstimatedTimeMs());
    }

    @Transactional(readOnly = true)
    public List<JobResponse> getFailedJobs(){
        return this.aiJobsRepository.findByStatusOrderByCreatedAtDesc(JobStatus.FAILED)
                .stream().map(this::toJobResponse).toList();
    }

    public JobResponse requeueFailedJob(String jobId){
        AiJobs job = this.aiJobsRepository.findByIdWithUser(jobId).orElseThrow(() -> new ResourceNotFoundException("Job not found with id: " + jobId));
        Users user = job.getUser();
        if (job.getStatus() != JobStatus.FAILED)
            throw new IllegalStateException("Only FAILED jobs can be requeued");

        job.setStatus(JobStatus.QUEUED);
        job.setProgress(0);
        job.setRetryCount(0);
        job.setErrorMessage(null);
        job.setCompletedAt(null);
        this.aiJobsRepository.save(job);

        this.jobTracker.updateProgress(job.getId(), 0);
        this.progressPublisher.publishProgress(user.getId(), job.getId(), JobStatus.QUEUED, 0);

        JobQueueMessage message = new JobQueueMessage(job.getId(), user.getId(), user.getEmail(), job.getJobType(), user.getTier());
        jobQueueProducer.publish(message);
        return toJobResponse(job);
    }
    
    public JobResponse createJobAsync(Long userId, CreateJobRequest request){
        AiJobs job = createQueuedJob(userId, request);
        Users user = job.getUser();

        JobQueueMessage message = new JobQueueMessage(
                job.getId(), userId, user.getEmail(), job.getJobType(), user.getTier()
        );
        this.jobQueueProducer.publish(message);

        return toJobResponse(job);
    }

    private JobResponse toJobResponse(AiJobs job) {
        JobReportResponse reportResponse = null;
        if (job.getReport() != null) {
            JobReports r = job.getReport();
            reportResponse = new JobReportResponse(
                    r.getScore(),
                    r.getSummary(),
                    r.getExtractedJson(),
                    r.getCreatedAt()
            );
        }
        return new JobResponse(
                job.getId(),
                job.getFileName(),
                job.getJobType(),
                job.getStatus(),
                job.getProgress(),
                job.getProcessingTimeMs(),
                job.getErrorMessage(),
                job.getCreatedAt(),
                job.getCompletedAt(),
                reportResponse
        );
    }
}
