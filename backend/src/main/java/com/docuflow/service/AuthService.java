package com.docuflow.service;

import com.docuflow.domain.enums.AuthProvider;
import com.docuflow.domain.enums.Role;
import com.docuflow.domain.enums.UserStatus;
import com.docuflow.domain.enums.UserTier;
import com.docuflow.domain.exception.AccountLockedException;
import com.docuflow.domain.exception.ResourceNotFoundException;
import com.docuflow.domain.exception.TooManyLoginAttemptsException;
import com.docuflow.dto.LoginRequest;
import com.docuflow.dto.RegisterRequest;
import com.docuflow.dto.UserMeResponse;
import com.docuflow.pojo.Users;
import com.docuflow.repository.UserRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.temporal.ChronoUnit;
import java.util.Locale;

@Service
public class AuthService {

    public static final ZoneId VN_ZONE = ZoneId.of("Asia/Ho_Chi_Minh");
    private static final int MAX_FAILED_ATTEMPTS = 5;
    private static final long LOCK_MINUTES = 15;

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final int freeDailyLimit;
    private final int proDailyLimit;

    public AuthService(UserRepository userRepository, PasswordEncoder passwordEncoder,
                       @Value("${app.quota.free-daily-limit:5}") int freeDailyLimit,
                       @Value("${app.quota.pro-daily-limit:100}") int proDailyLimit) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
        this.freeDailyLimit = freeDailyLimit;
        this.proDailyLimit = proDailyLimit;
    }

    @Transactional
    public Users register(RegisterRequest request) {
        String email = request.email().trim().toLowerCase(Locale.ROOT);
        if (this.userRepository.findByEmail(email).isPresent()) {
            throw new IllegalStateException("Email đã được sử dụng");
        }

        Users u = new Users();
        u.setEmail(email);
        u.setFullName(request.fullName().trim());
        u.setPasswordHash(passwordEncoder.encode(request.password()));
        u.setProvider(AuthProvider.LOCAL);
        u.setRole(Role.USER);
        u.setTier(UserTier.FREE);
        u.setStatus(UserStatus.ACTIVE);
        u.setDailyQuotaUsed(0);
        u.setQuotaResetDate(LocalDate.now(VN_ZONE));
        u.setFailedLoginAttempts(0);

        return userRepository.save(u);
    }

    @Transactional(noRollbackFor = {BadCredentialsException.class, TooManyLoginAttemptsException.class})
    public Users login(LoginRequest request) {
        String email = request.email().trim().toLowerCase(Locale.ROOT);
        Users u = this.userRepository.findByEmail(email)
                .orElseThrow(() -> new BadCredentialsException("Email hoặc mật khẩu không đúng"));

        if (u.getStatus() == UserStatus.LOCKED) {
            throw new AccountLockedException("Tài khoản của bạn đã bị khóa");
        }

        Instant now = Instant.now();
        if (u.getLockedUntil() != null) {
            if (u.getLockedUntil().isAfter(now)) {
                throw new TooManyLoginAttemptsException(
                        "Tài khoản tạm khóa 15 phút do nhập sai mật khẩu quá 5 lần"
                );
            }
            u.setFailedLoginAttempts(0);
            u.setLockedUntil(null);
        }

        if (u.getPasswordHash() == null || !passwordEncoder.matches(request.password(), u.getPasswordHash())) {
            int attempts = (u.getFailedLoginAttempts() == null ? 0 : u.getFailedLoginAttempts()) + 1;
            u.setFailedLoginAttempts(attempts);
            if (attempts >= MAX_FAILED_ATTEMPTS) {
                u.setLockedUntil(now.plus(LOCK_MINUTES, ChronoUnit.MINUTES));
                this.userRepository.save(u);
                throw new TooManyLoginAttemptsException(
                        "Tài khoản tạm khóa 15 phút do nhập sai mật khẩu quá 5 lần"
                );
            }
            this.userRepository.save(u);
            throw new BadCredentialsException("Email hoặc mật khẩu không đúng");
        }

        u.setFailedLoginAttempts(0);
        u.setLockedUntil(null);
        normalizeUserTierAndQuota(u);
        return this.userRepository.save(u);
    }

    @Transactional
    public UserMeResponse getMe(Long userId) {
        Users u = this.userRepository.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy người dùng với id: " + userId));
        if (normalizeUserTierAndQuota(u)) {
            this.userRepository.save(u);
        }
        return toUserMeResponse(u);
    }

    public boolean normalizeUserTierAndQuota(Users user) {
        boolean changed = false;
        if (user.getTier() == UserTier.PRO
                && user.getTierExpiresAt() != null
                && user.getTierExpiresAt().isBefore(Instant.now())) {
            user.setTier(UserTier.FREE);
            user.setTierExpiresAt(null);
            changed = true;
        }
        LocalDate todayVn = LocalDate.now(VN_ZONE);
        if (user.getQuotaResetDate() == null || !user.getQuotaResetDate().equals(todayVn)) {
            user.setDailyQuotaUsed(0);
            user.setQuotaResetDate(todayVn);
            changed = true;
        }
        return changed;
    }

    public UserMeResponse toUserMeResponse(Users user) {
        boolean isPro = user.getTier() == UserTier.PRO;
        return new UserMeResponse(
                user.getId(),
                user.getEmail(),
                user.getFullName(),
                user.getProvider(),
                user.getRole(),
                user.getTier(),
                user.getStatus(),
                user.getTierExpiresAt(),
                user.getDailyQuotaUsed(),
                isPro ? proDailyLimit : freeDailyLimit,
                isPro ? 50_000 : 15_000,
                isPro ? 10 : 2,
                isPro ? 10 : 2
        );
    }
}
