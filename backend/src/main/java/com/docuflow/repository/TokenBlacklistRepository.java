package com.docuflow.repository;

import com.docuflow.pojo.TokenBlacklist;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.Instant;

public interface TokenBlacklistRepository extends JpaRepository<TokenBlacklist, String> {
    void deleteByExpiresAtBefore(Instant now);
}
