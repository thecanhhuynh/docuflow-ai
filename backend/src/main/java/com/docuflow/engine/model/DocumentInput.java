package com.docuflow.engine.model;

import com.docuflow.domain.enums.UserTier;
import com.docuflow.domain.enums.JobType;

public record DocumentInput(String jobId, String fileName,
        String rawContent, JobType jobType, UserTier userTier, String referenceContext)
{
    public DocumentInput(String jobId, String fileName, String rawContent,
                         JobType jobType, UserTier userTier) {
        this(jobId, fileName, rawContent, jobType, userTier, null);
    }
}
