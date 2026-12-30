package com.docuflow.cache;

import com.docuflow.pojo.TokenBlacklist;
import com.docuflow.repository.TokenBlacklistRepository;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;

@Service
public class TokenBlacklistService {

    private final TokenBlacklistRepository tokenBlacklistRepository;

    public TokenBlacklistService(TokenBlacklistRepository tokenBlacklistRepository) {
        this.tokenBlacklistRepository = tokenBlacklistRepository;
    }

    @Transactional
    public void blacklist(String jti, Instant expiresAt) {
        if (jti == null || jti.isBlank() || expiresAt == null) {
            return;
        }
        tokenBlacklistRepository.save(new TokenBlacklist(jti, expiresAt));
    }

    @Transactional(readOnly = true)
    public boolean isBlacklisted(String jti) {
        if (jti == null || jti.isBlank()) {
            return false;
        }
        return tokenBlacklistRepository.findById(jti)
                .map(entry -> entry.getExpiresAt().isAfter(Instant.now()))
                .orElse(false);
    }

    @Scheduled(fixedRate = 3_600_000)
    @Transactional
    public void purgeExpired() {
        tokenBlacklistRepository.deleteByExpiresAtBefore(Instant.now());
    }
}
