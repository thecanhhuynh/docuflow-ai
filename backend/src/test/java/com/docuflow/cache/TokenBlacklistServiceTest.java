package com.docuflow.cache;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.Instant;

import static org.junit.jupiter.api.Assertions.*;

class TokenBlacklistServiceTest {

    private TokenBlacklistService blacklistService;

    @BeforeEach
    void setUp() {
        blacklistService = new TokenBlacklistService();
    }

    @Test
    void isBlacklisted_UnknownOrNullJti_ShouldReturnFalse() {
        assertFalse(blacklistService.isBlacklisted(null));
        assertFalse(blacklistService.isBlacklisted("unknown-jti"));
    }

    @Test
    void blacklist_ValidFutureExpiry_ShouldReturnTrue() {
        blacklistService.blacklist("jti-1", Instant.now().plusSeconds(60));
        assertTrue(blacklistService.isBlacklisted("jti-1"));
    }

    @Test
    void isBlacklisted_ExpiredEntry_ShouldAutoRemoveAndReturnFalse() {
        blacklistService.blacklist("jti-expired", Instant.now().minusSeconds(5));
        assertFalse(blacklistService.isBlacklisted("jti-expired"));
    }

    @Test
    void purgeExpired_ShouldRemoveOnlyExpiredEntries() {
        blacklistService.blacklist("old-1", Instant.now().minusSeconds(10));
        blacklistService.blacklist("active-1", Instant.now().plusSeconds(60));

        blacklistService.purgeExpired();

        assertFalse(blacklistService.isBlacklisted("old-1"));
        assertTrue(blacklistService.isBlacklisted("active-1"));
    }
}
