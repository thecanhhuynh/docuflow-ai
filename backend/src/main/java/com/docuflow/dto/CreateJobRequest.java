package com.docuflow.dto;


import com.docuflow.domain.enums.JobType;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record CreateJobRequest(
        @NotBlank(message = "File name must not be blank")
        @Size(max = 255, message = "File name must not exceed 255 characters")
        String fileName,

        @NotBlank(message = "Raw content must not be blank")
        @Size(min = 20, max = 50_000, message = "Raw content length must be between 20 and 50000 characters")
        String rawContent,

        @NotNull(message = "Job type is required")
        JobType jobType,

        @Size(max = 20_000, message = "Reference context must not exceed 20000 characters")
        String referenceContext
)
{
        public CreateJobRequest(String fileName, String rawContent, JobType jobType) {
                this(fileName, rawContent, jobType, null);
        }
}
