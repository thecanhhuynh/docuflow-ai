package com.docuflow.service;

import com.docuflow.cache.InMemoryJobTracker;
import com.docuflow.domain.enums.JobStatus;
import com.docuflow.dto.AdminStatsResponse;
import com.docuflow.dto.JobProgressEvent;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.messaging.simp.SimpMessagingTemplate;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class JobProgressPublisherTest {

    @Mock
    private SimpMessagingTemplate messagingTemplate;
    @Mock
    private InMemoryJobTracker jobTracker;

    private JobProgressPublisher publisher;

    @BeforeEach
    void setUp() {
        publisher = new JobProgressPublisher(messagingTemplate, jobTracker);
    }

    @Test
    void publishProgress_ShouldSendToUserQueueAndBroadcastAdminStats() {
        when(jobTracker.activeCount()).thenReturn(3);

        publisher.publishProgress(7L, "job-1", JobStatus.EXTRACTING, 30);

        ArgumentCaptor<JobProgressEvent> eventCaptor = ArgumentCaptor.forClass(JobProgressEvent.class);
        verify(messagingTemplate).convertAndSendToUser(eq("7"), eq("/queue/job-progress"), eventCaptor.capture());

        JobProgressEvent sent = eventCaptor.getValue();
        assertEquals("job-1", sent.jobId());
        assertEquals(JobStatus.EXTRACTING, sent.status());
        assertEquals(30, sent.progress());
        assertNull(sent.score());

        ArgumentCaptor<AdminStatsResponse> statsCaptor = ArgumentCaptor.forClass(AdminStatsResponse.class);
        verify(messagingTemplate).convertAndSend(eq("/topic/admin-stats"), statsCaptor.capture());
        assertEquals(3L, statsCaptor.getValue().activeJobs());
    }

    @Test
    void publishCompleted_ShouldSendScoreAndBroadcastAdminStats() {
        when(jobTracker.activeCount()).thenReturn(0);

        publisher.publishCompleted(7L, "job-1", 92, "Great CV");

        ArgumentCaptor<JobProgressEvent> eventCaptor = ArgumentCaptor.forClass(JobProgressEvent.class);
        verify(messagingTemplate).convertAndSendToUser(eq("7"), eq("/queue/job-progress"), eventCaptor.capture());

        JobProgressEvent sent = eventCaptor.getValue();
        assertEquals(JobStatus.COMPLETED, sent.status());
        assertEquals(100, sent.progress());
        assertEquals(92, sent.score());
        assertEquals("Great CV", sent.summary());

        verify(messagingTemplate).convertAndSend(eq("/topic/admin-stats"), org.mockito.ArgumentMatchers.any(AdminStatsResponse.class));
    }

    @Test
    void publishFailed_ShouldSendErrorAndBroadcastAdminStats() {
        when(jobTracker.activeCount()).thenReturn(0);

        publisher.publishFailed(7L, "job-2", "AI timeout");

        ArgumentCaptor<JobProgressEvent> eventCaptor = ArgumentCaptor.forClass(JobProgressEvent.class);
        verify(messagingTemplate).convertAndSendToUser(eq("7"), eq("/queue/job-progress"), eventCaptor.capture());

        JobProgressEvent sent = eventCaptor.getValue();
        assertEquals(JobStatus.FAILED, sent.status());
        assertEquals("AI timeout", sent.errorMessage());

        verify(messagingTemplate).convertAndSend(eq("/topic/admin-stats"), org.mockito.ArgumentMatchers.any(AdminStatsResponse.class));
    }
}
