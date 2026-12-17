package com.docuflow.dto;

import java.time.Instant;

public record JobReportResponse(Integer score, String summary, String extractedJson, Instant createdAt){
}
