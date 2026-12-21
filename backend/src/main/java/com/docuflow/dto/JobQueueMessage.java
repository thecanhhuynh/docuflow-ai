package com.docuflow.dto;

import com.docuflow.domain.enums.JobType;
import com.docuflow.domain.enums.UserTier;

public record JobQueueMessage(
        String jobId,
        Long userId,
        String userEmail,
        JobType jobType,
        UserTier userTier
) {
}
