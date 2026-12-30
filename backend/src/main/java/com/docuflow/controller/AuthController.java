package com.docuflow.controller;

import com.docuflow.cache.TokenBlacklistService;
import com.docuflow.dto.LoginRequest;
import com.docuflow.dto.RegisterRequest;
import com.docuflow.dto.UserMeResponse;
import com.docuflow.pojo.Users;
import com.docuflow.security.JwtService;
import com.docuflow.security.UserPrincipal;
import com.docuflow.service.AuthService;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseCookie;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/auth")
public class AuthController {

    private final AuthService authService;
    private final JwtService jwtService;
    private final TokenBlacklistService blacklistService;
    private final String cookieName;

    public AuthController(
            AuthService authService,
            JwtService jwtService,
            TokenBlacklistService blacklistService,
            @Value("${app.jwt.cookie-name:DOCUFLOW_TOKEN}") String cookieName) {
        this.authService = authService;
        this.jwtService = jwtService;
        this.blacklistService = blacklistService;
        this.cookieName = cookieName;
    }

    @PostMapping("/register")
    public ResponseEntity<UserMeResponse> register(
            @Valid @RequestBody RegisterRequest request,
            HttpServletResponse response) {
        Users user = authService.register(request);
        attachJwtCookie(response, user);
        return ResponseEntity.status(HttpStatus.CREATED).body(authService.toUserMeResponse(user));
    }

    @PostMapping("/login")
    public ResponseEntity<UserMeResponse> login(
            @Valid @RequestBody LoginRequest request,
            HttpServletResponse response) {
        Users user = authService.login(request);
        attachJwtCookie(response, user);
        return ResponseEntity.ok(authService.toUserMeResponse(user));
    }

    @GetMapping("/me")
    public ResponseEntity<UserMeResponse> getCurrentUser(@AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.ok(authService.getMe(principal.userId()));
    }

    @PostMapping("/logout")
    public ResponseEntity<Void> logout(@AuthenticationPrincipal UserPrincipal principal, HttpServletResponse response) {
        if (principal != null && principal.tokenJti() != null) {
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

    private void attachJwtCookie(HttpServletResponse response, Users user) {
        String jwt = jwtService.generateToken(user);
        ResponseCookie cookie = ResponseCookie.from(cookieName, jwt)
                .httpOnly(true)
                .secure(false)
                .path("/")
                .sameSite("Lax")
                .maxAge(jwtService.getExpirationSeconds())
                .build();
        response.addHeader(HttpHeaders.SET_COOKIE, cookie.toString());
    }
}
