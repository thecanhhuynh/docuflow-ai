package com.docuflow.service;


import com.docuflow.cache.InMemoryJobTracker;
import com.docuflow.domain.enums.JobStatus;
import com.docuflow.dto.AdminStatsResponse;
import com.docuflow.dto.JobProgressEvent;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.Map;

@Service
public class JobProgressPublisher {

    private final SimpMessagingTemplate messagingTemplate;
    private final InMemoryJobTracker jobTracker;


    public JobProgressPublisher(SimpMessagingTemplate messagingTemplate, InMemoryJobTracker jobTracker) {
        this.messagingTemplate = messagingTemplate;
        this.jobTracker = jobTracker;
    }

    public void publishProgress(Long userId, String jobId, JobStatus status, int progress){
        JobProgressEvent event = new JobProgressEvent(jobId, status, progress, null, null, null, Instant.now());
        messagingTemplate.convertAndSendToUser(String.valueOf(userId), "/queue/job-progress", event);
        this.publishAdminStats();
    }

    public void publishCompleted(Long userId, String jobId, int score, String summary){
        JobProgressEvent event = new JobProgressEvent(jobId, JobStatus.COMPLETED, 100, score, summary, null, Instant.now());
        messagingTemplate.convertAndSendToUser(String.valueOf(userId), "/queue/job-progress",event);
        this.publishAdminStats();
    }

    public void publishFailed(Long userId, String jobId, String errorMessage){
        JobProgressEvent event = new JobProgressEvent(jobId, JobStatus.FAILED, 0, null, null, errorMessage, Instant.now());
        messagingTemplate.convertAndSendToUser(String.valueOf(userId), "/queue/job-progress", event);
        this.publishAdminStats();
    }


    public void publishAdminStats(){
        messagingTemplate.convertAndSend(
                "/topic/admin-stats",
                new AdminStatsResponse(
                        jobTracker.activeCount(),
                        Instant.now()
                )
        );
    }

}
