package com.docuflow.service;

import com.docuflow.domain.enums.AuthProvider;
import com.docuflow.domain.enums.Role;
import com.docuflow.domain.enums.UserStatus;
import com.docuflow.domain.enums.UserTier;
import com.docuflow.domain.exception.AccountLockedException;
import com.docuflow.domain.exception.TooManyLoginAttemptsException;
import com.docuflow.dto.LoginRequest;
import com.docuflow.dto.RegisterRequest;
import com.docuflow.dto.UserMeResponse;
import com.docuflow.pojo.Users;
import com.docuflow.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.time.Instant;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class AuthServiceTest {

    @Mock
    private UserRepository userRepository;

    private PasswordEncoder passwordEncoder;
    private AuthService authService;

    @BeforeEach
    void setUp() {
        passwordEncoder = new BCryptPasswordEncoder();
        authService = new AuthService(userRepository, passwordEncoder, 5, 100);
    }

    private Users localUser(String email, String rawPassword) {
        Users u = new Users();
        u.setId(1L);
        u.setEmail(email);
        u.setFullName("Local User");
        u.setPasswordHash(passwordEncoder.encode(rawPassword));
        u.setProvider(AuthProvider.LOCAL);
        u.setRole(Role.USER);
        u.setTier(UserTier.FREE);
        u.setStatus(UserStatus.ACTIVE);
        u.setDailyQuotaUsed(0);
        u.setQuotaResetDate(LocalDate.now(AuthService.VN_ZONE));
        u.setFailedLoginAttempts(0);
        return u;
    }

    @Test
    void register_NewEmail_ShouldHashPasswordNormalizeEmailAndSave() {
        when(userRepository.findByEmail("new@docuflow.ai")).thenReturn(Optional.empty());
        when(userRepository.save(any(Users.class))).thenAnswer(inv -> {
            Users saved = inv.getArgument(0);
            saved.setId(10L);
            return saved;
        });

        Users result = authService.register(new RegisterRequest("  NEW@DocuFlow.ai ", "Secret123!", "  Nguyen Van A  "));

        assertEquals(10L, result.getId());
        assertEquals("new@docuflow.ai", result.getEmail());
        assertEquals("Nguyen Van A", result.getFullName());
        assertEquals(AuthProvider.LOCAL, result.getProvider());
        assertEquals(UserStatus.ACTIVE, result.getStatus());
        assertEquals(UserTier.FREE, result.getTier());
        assertEquals(LocalDate.now(AuthService.VN_ZONE), result.getQuotaResetDate());
        assertTrue(passwordEncoder.matches("Secret123!", result.getPasswordHash()));
    }

    @Test
    void register_DuplicateEmail_ShouldThrowIllegalState() {
        when(userRepository.findByEmail("dup@docuflow.ai")).thenReturn(Optional.of(localUser("dup@docuflow.ai", "Secret123!")));

        assertThrows(IllegalStateException.class,
                () -> authService.register(new RegisterRequest("DUP@docuflow.ai", "Secret123!", "Dup")));

        verify(userRepository, never()).save(any());
    }

    @Test
    void login_ValidPassword_ShouldResetFailedAttemptsAndReturnUser() {
        Users user = localUser("user@docuflow.ai", "Secret123!");
        user.setFailedLoginAttempts(3);
        when(userRepository.findByEmail("user@docuflow.ai")).thenReturn(Optional.of(user));
        when(userRepository.save(any(Users.class))).thenAnswer(inv -> inv.getArgument(0));

        Users loggedIn = authService.login(new LoginRequest("USER@docuflow.ai", "Secret123!"));

        assertEquals(0, loggedIn.getFailedLoginAttempts());
        assertNull(loggedIn.getLockedUntil());
        verify(userRepository).save(user);
    }

    @Test
    void login_WrongPasswordBefore5Attempts_ShouldIncrementAndThrowBadCredentials() {
        Users user = localUser("user@docuflow.ai", "Secret123!");
        user.setFailedLoginAttempts(2);
        when(userRepository.findByEmail("user@docuflow.ai")).thenReturn(Optional.of(user));

        assertThrows(BadCredentialsException.class,
                () -> authService.login(new LoginRequest("user@docuflow.ai", "WrongPass")));

        assertEquals(3, user.getFailedLoginAttempts());
        assertNull(user.getLockedUntil());
        verify(userRepository).save(user);
    }

    @Test
    void login_WrongPasswordOn5thAttempt_ShouldLockFor15MinutesAndThrowTooManyAttempts() {
        Users user = localUser("user@docuflow.ai", "Secret123!");
        user.setFailedLoginAttempts(4);
        when(userRepository.findByEmail("user@docuflow.ai")).thenReturn(Optional.of(user));

        assertThrows(TooManyLoginAttemptsException.class,
                () -> authService.login(new LoginRequest("user@docuflow.ai", "WrongPass")));

        assertEquals(5, user.getFailedLoginAttempts());
        assertNotNull(user.getLockedUntil());
        assertTrue(user.getLockedUntil().isAfter(Instant.now().plus(14, ChronoUnit.MINUTES)));
        verify(userRepository).save(user);
    }

    @Test
    void login_WhileTemporarilyLocked_ShouldRejectImmediatelyWithoutCheckingPassword() {
        Users user = localUser("user@docuflow.ai", "Secret123!");
        user.setFailedLoginAttempts(5);
        user.setLockedUntil(Instant.now().plus(10, ChronoUnit.MINUTES));
        when(userRepository.findByEmail("user@docuflow.ai")).thenReturn(Optional.of(user));

        assertThrows(TooManyLoginAttemptsException.class,
                () -> authService.login(new LoginRequest("user@docuflow.ai", "Secret123!")));

        verify(userRepository, never()).save(any());
    }

    @Test
    void login_AfterTemporaryLockExpired_ShouldAllowLoginAndResetLock() {
        Users user = localUser("user@docuflow.ai", "Secret123!");
        user.setFailedLoginAttempts(5);
        user.setLockedUntil(Instant.now().minus(1, ChronoUnit.MINUTES));
        when(userRepository.findByEmail("user@docuflow.ai")).thenReturn(Optional.of(user));
        when(userRepository.save(any(Users.class))).thenAnswer(inv -> inv.getArgument(0));

        Users loggedIn = authService.login(new LoginRequest("user@docuflow.ai", "Secret123!"));

        assertEquals(0, loggedIn.getFailedLoginAttempts());
        assertNull(loggedIn.getLockedUntil());
    }

    @Test
    void login_AdminLockedAccount_ShouldThrowAccountLockedException() {
        Users user = localUser("locked@docuflow.ai", "Secret123!");
        user.setStatus(UserStatus.LOCKED);
        when(userRepository.findByEmail("locked@docuflow.ai")).thenReturn(Optional.of(user));

        assertThrows(AccountLockedException.class,
                () -> authService.login(new LoginRequest("locked@docuflow.ai", "Secret123!")));
    }

    @Test
    void getMe_ExpiredProAndNewVnDay_ShouldDowngradeToFreeAndResetQuota() {
        Users user = localUser("pro@docuflow.ai", "Secret123!");
        user.setTier(UserTier.PRO);
        user.setTierExpiresAt(Instant.now().minus(1, ChronoUnit.HOURS));
        user.setDailyQuotaUsed(42);
        user.setQuotaResetDate(LocalDate.now(AuthService.VN_ZONE).minusDays(1));
        when(userRepository.findById(1L)).thenReturn(Optional.of(user));

        UserMeResponse me = authService.getMe(1L);

        assertEquals(UserTier.FREE, me.tier());
        assertNull(me.tierExpiresAt());
        assertEquals(0, me.dailyQuotaUsed());
        assertEquals(5, me.dailyQuotaLimit());
        assertEquals(15_000, me.maxInputChars());
        assertEquals(2, me.maxFileSizeMb());
        assertEquals(2, me.maxConcurrentJobs());
        verify(userRepository).save(user);
    }
}
