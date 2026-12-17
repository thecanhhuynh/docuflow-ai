package com.docuflow.security;

import com.docuflow.domain.enums.Role;
import com.docuflow.domain.enums.UserTier;

import java.time.Instant;

public record UserPrincipal(Long userId, String email, Role role, UserTier userTier, String tokenJti, Instant tokenExpiresAt) {
    public boolean isAdmin(){
        return role == Role.ADMIN;
    }
}
