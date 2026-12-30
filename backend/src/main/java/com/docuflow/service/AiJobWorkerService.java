package com.docuflow.service;


import com.docuflow.cache.EtaCalculator;
import com.docuflow.cache.InMemoryJobTracker;
import com.docuflow.domain.enums.JobStatus;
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
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.time.Instant;

@Service
public class AiJobWorkerService {
    private static final Logger log = LoggerFactory.getLogger(AiJobWorkerService.class);
    private static final int MAX_ATTEMPTS = 3;

    private final AiJobsRepository aiJobsRepository;
    private final JobReportsRepository jobReportsRepository;
    private final ProcessorFactory processorFactory;
    private final AiScoringStrategy scoringStrategy;
    private final EtaCalculator etaCalculator;
    private final InMemoryJobTracker jobTracker;
    private final JobProgressPublisher progressPublisher;

    public AiJobWorkerService(AiJobsRepository aiJobsRepository, JobReportsRepository jobReportsRepository, ProcessorFactory processorFactory, AiScoringStrategy scoringStrategy, EtaCalculator etaCalculator, InMemoryJobTracker jobTracker, JobProgressPublisher progressPublisher) {
        this.aiJobsRepository = aiJobsRepository;
        this.jobReportsRepository = jobReportsRepository;
        this.processorFactory = processorFactory;
        this.scoringStrategy = scoringStrategy;
        this.etaCalculator = etaCalculator;
        this.jobTracker = jobTracker;
        this.progressPublisher = progressPublisher;
    }


    public void processMessage(JobQueueMessage message){
        AiJobs job = aiJobsRepository.findById(message.jobId()).orElse(null);
        if (job == null || job.getStatus() == JobStatus.COMPLETED)
            return;

        try{
            AbstractAiProcessor processor = processorFactory.getProcessor(message.jobType());
            DocumentInput input = new DocumentInput(
                    job.getId(),
                    job.getFileName(),
                    job.getRawContent(),
                    job.getJobType(),
                    message.userTier(),
                    job.getReferenceContext()
            );

            AnalysisResult result = processor.process(input, scoringStrategy,
                    ((status, progress) -> {
                        jobTracker.updateProgress(job.getId(), progress);
                        progressPublisher.publishProgress(message.userId(), job.getId(), status, progress);
                    }));

            Instant completedAt = Instant.now();
            long totalDurationMs = job.getCreatedAt() != null
                    ? Math.max(result.getProcessingTimeMs(), Duration.between(job.getCreatedAt(), completedAt).toMillis())
                    : result.getProcessingTimeMs();

            job.setStatus(JobStatus.COMPLETED);
            job.setProgress(100);
            job.setProcessingTimeMs(totalDurationMs);
            job.setErrorMessage(null);
            job.setCompletedAt(completedAt);

            JobReports report = new JobReports();
            report.setJob(job);
            report.setScore(result.getScore());
            report.setSummary(result.getSummary());
            report.setExtractedJson(result.getExtractedJson());
            report.setCreatedAt(completedAt);

            job.setReport(report);
            jobReportsRepository.save(report);
            aiJobsRepository.save(job);

            etaCalculator.record(totalDurationMs);
            jobTracker.remove(job.getId());
            progressPublisher.publishCompleted(
                    message.userId(), job.getId(), result.getScore(), result.getSummary()
            );
        } catch (RuntimeException e) {
            int attempts = (job.getRetryCount() == null ? 0 : job.getRetryCount()) + 1;
            log.warn("Job {} failed on attempt {}/{}: {}", job.getId(), attempts, MAX_ATTEMPTS, e.getMessage());
            job.setRetryCount(attempts);
            job.setErrorMessage(e.getMessage());

            if (attempts >= MAX_ATTEMPTS){
                job.setStatus(JobStatus.FAILED);
                job.setCompletedAt(Instant.now());
                jobTracker.remove(job.getId());
                progressPublisher.publishFailed(message.userId(), job.getId(), e.getMessage());
            }
            aiJobsRepository.save(job);

            throw e;
        }
    }
}
