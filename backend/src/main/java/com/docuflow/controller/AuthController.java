package com.docuflow.controller;


import com.docuflow.cache.TokenBlacklistService;
import com.docuflow.domain.enums.UserTier;
import com.docuflow.domain.exception.ResourceNotFoundException;
import com.docuflow.dto.UserMeResponse;
import com.docuflow.pojo.Users;
import com.docuflow.repository.UserRepository;
import com.docuflow.security.UserPrincipal;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseCookie;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/auth")
public class AuthController {

    private final UserRepository userRepository;
    private final TokenBlacklistService blacklistService;
    private final String cookieName;
    private final int freeDailyLimit;
    private final int proDailyLimit;

    public AuthController(UserRepository userRepository, TokenBlacklistService blacklistService,
                          @Value("${app.jwt.cookie-name:DOCUFLOW_TOKEN}") String cookieName,
                          @Value("${app.quota.free-daily-limit:5}") int freeDailyLimit,
                          @Value("${app.quota.pro-daily-limit:100}") int proDailyLimit) {
        this.userRepository = userRepository;
        this.blacklistService = blacklistService;
        this.cookieName = cookieName;
        this.freeDailyLimit = freeDailyLimit;
        this.proDailyLimit = proDailyLimit;
    }

    @GetMapping("/me")
    public ResponseEntity<UserMeResponse> getCurrentUser(@AuthenticationPrincipal UserPrincipal principal){
        Users user = this.userRepository.findById(principal.userId()).orElseThrow(() -> new ResourceNotFoundException("User not found with id: " + principal.userId()));
        int limit = user.getTier() == UserTier.PRO ? proDailyLimit : freeDailyLimit;
        return ResponseEntity.ok(new UserMeResponse(
                user.getId(),
                user.getEmail(),
                user.getFullName(),
                user.getProvider(),
                user.getRole(),
                user.getTier(),
                user.getDailyQuotaUsed(),
                limit
        ));
    }

    @PostMapping("/logout")
    public ResponseEntity<Void> logout(@AuthenticationPrincipal UserPrincipal principal, HttpServletResponse response){
        if (principal != null && principal.tokenJti() != null){
            this.blacklistService.blacklist(principal.tokenJti(), principal.tokenExpiresAt());
        }
        ResponseCookie clearCookie = ResponseCookie.from(cookieName, "")
                .httpOnly(true)
                .secure(false)
                .path("/")
                .sameSite("Lax")
                .maxAge(0)
                .build();
        response.addHeader(HttpHeaders.SET_COOKIE, clearCookie.toString());

        return ResponseEntity.noContent().build();

    }
}
