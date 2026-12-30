package com.docuflow.cache;

import com.docuflow.pojo.TokenBlacklist;
import com.docuflow.repository.TokenBlacklistRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Instant;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class TokenBlacklistServiceTest {

    @Mock
    private TokenBlacklistRepository tokenBlacklistRepository;

    private TokenBlacklistService blacklistService;

    @BeforeEach
    void setUp() {
        blacklistService = new TokenBlacklistService(tokenBlacklistRepository);
    }

    @Test
    void isBlacklisted_NullOrBlankOrUnknownJti_ShouldReturnFalse() {
        assertFalse(blacklistService.isBlacklisted(null));
        assertFalse(blacklistService.isBlacklisted("   "));

        when(tokenBlacklistRepository.findById("unknown-jti")).thenReturn(Optional.empty());
        assertFalse(blacklistService.isBlacklisted("unknown-jti"));
    }

    @Test
    void blacklist_ValidFutureExpiry_ShouldSaveToRepository() {
        Instant expiresAt = Instant.now().plusSeconds(60);

        blacklistService.blacklist("jti-1", expiresAt);

        ArgumentCaptor<TokenBlacklist> captor = ArgumentCaptor.forClass(TokenBlacklist.class);
        verify(tokenBlacklistRepository).save(captor.capture());
        assertEquals("jti-1", captor.getValue().getJti());
        assertEquals(expiresAt, captor.getValue().getExpiresAt());
    }

    @Test
    void blacklist_NullOrBlank_ShouldDoNothing() {
        blacklistService.blacklist(null, Instant.now().plusSeconds(60));
        blacklistService.blacklist("  ", Instant.now().plusSeconds(60));
        blacklistService.blacklist("jti-1", null);

        verifyNoInteractions(tokenBlacklistRepository);
    }

    @Test
    void isBlacklisted_ValidFutureEntry_ShouldReturnTrue() {
        when(tokenBlacklistRepository.findById("jti-1"))
                .thenReturn(Optional.of(new TokenBlacklist("jti-1", Instant.now().plusSeconds(60))));

        assertTrue(blacklistService.isBlacklisted("jti-1"));
    }

    @Test
    void isBlacklisted_ExpiredEntry_ShouldReturnFalse() {
        when(tokenBlacklistRepository.findById("jti-expired"))
                .thenReturn(Optional.of(new TokenBlacklist("jti-expired", Instant.now().minusSeconds(5))));

        assertFalse(blacklistService.isBlacklisted("jti-expired"));
    }

    @Test
    void purgeExpired_ShouldDelegateToRepository() {
        blacklistService.purgeExpired();

        verify(tokenBlacklistRepository).deleteByExpiresAtBefore(any(Instant.class));
    }
}
