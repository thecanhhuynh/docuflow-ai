package com.docuflow.dto;

import com.docuflow.domain.enums.AuthProvider;
import com.docuflow.domain.enums.Role;
import com.docuflow.domain.enums.UserTier;

public record UserMeResponse(
        Long id,
        String email,
        String fullName,
        AuthProvider provider,
        Role role,
        UserTier tier,
        Integer dailyQuotaUsed,
        int dailyQuotaLimit
) {
}
