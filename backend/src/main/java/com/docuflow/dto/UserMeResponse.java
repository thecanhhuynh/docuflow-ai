package com.docuflow.dto;

import com.docuflow.domain.enums.AuthProvider;
import com.docuflow.domain.enums.Role;
import com.docuflow.domain.enums.UserStatus;
import com.docuflow.domain.enums.UserTier;

import java.time.Instant;

public record UserMeResponse(
        Long id,
        String email,
        String fullName,
        AuthProvider provider,
        Role role,
        UserTier tier,
        UserStatus status,
        Instant tierExpiresAt,
        Integer dailyQuotaUsed,
        int dailyQuotaLimit,
        int maxInputChars,
        int maxFileSizeMb,
        int maxConcurrentJobs
) {
}
