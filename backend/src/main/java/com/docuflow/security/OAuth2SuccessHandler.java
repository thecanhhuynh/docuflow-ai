package com.docuflow.security;

import com.docuflow.domain.enums.AuthProvider;
import com.docuflow.domain.enums.Role;
import com.docuflow.domain.enums.UserStatus;
import com.docuflow.domain.enums.UserTier;
import com.docuflow.pojo.Users;
import com.docuflow.repository.UserRepository;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseCookie;
import org.springframework.security.core.Authentication;
import org.springframework.security.oauth2.client.authentication.OAuth2AuthenticationToken;
import org.springframework.security.oauth2.core.user.OAuth2User;
import org.springframework.security.web.authentication.AuthenticationSuccessHandler;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.time.LocalDate;
import java.time.ZoneId;

@Component
public class OAuth2SuccessHandler implements AuthenticationSuccessHandler {

    private static final ZoneId VN_ZONE = ZoneId.of("Asia/Ho_Chi_Minh");

    private final UserRepository userRepository;
    private final JwtService jwtService;
    private final String cookieName;
    private final String frontendRedirectUrl;

    public OAuth2SuccessHandler(
            UserRepository userRepository,
            JwtService jwtService,
            @Value("${app.jwt.cookie-name:DOCUFLOW_TOKEN}") String cookieName,
            @Value("${app.jwt.frontend-redirect-url:http://localhost:5173/dashboard}") String frontendRedirectUrl) {
        this.userRepository = userRepository;
        this.jwtService = jwtService;
        this.cookieName = cookieName;
        this.frontendRedirectUrl = frontendRedirectUrl;
    }

    @Override
    public void onAuthenticationSuccess(
            HttpServletRequest request,
            HttpServletResponse response,
            Authentication authentication) throws IOException, ServletException {

        OAuth2AuthenticationToken oauthToken = (OAuth2AuthenticationToken) authentication;
        OAuth2User oauthUser = oauthToken.getPrincipal();

        String registrationId = oauthToken.getAuthorizedClientRegistrationId();
        AuthProvider provider = "github".equalsIgnoreCase(registrationId)
                ? AuthProvider.GITHUB
                : AuthProvider.GOOGLE;

        String email = oauthUser.getAttribute("email");
        if (email == null || email.isBlank()) {
            String login = oauthUser.getAttribute("login");
            email = (login != null ? login : "unknown") + "@users.noreply.github.com";
        }
        email = email.trim().toLowerCase();

        String fullName = oauthUser.getAttribute("name");
        if (fullName == null || fullName.isBlank()) {
            String login = oauthUser.getAttribute("login");
            fullName = (login != null && !login.isBlank()) ? login : email;
        }

        final String finalEmail = email;
        final String finalFullName = fullName;
        Users user = userRepository.findByEmail(finalEmail)
                .map(existing -> {
                    existing.setFullName(finalFullName);
                    return existing;
                })
                .orElseGet(() -> {
                    Users newUser = new Users();
                    newUser.setEmail(finalEmail);
                    newUser.setFullName(finalFullName);
                    newUser.setProvider(provider);
                    newUser.setRole(Role.USER);
                    newUser.setStatus(UserStatus.ACTIVE);
                    newUser.setTier(UserTier.FREE);
                    newUser.setDailyQuotaUsed(0);
                    newUser.setQuotaResetDate(LocalDate.now(VN_ZONE));
                    return newUser;
                });

        if (user.getStatus() == UserStatus.LOCKED) {
            String separator = frontendRedirectUrl.contains("?") ? "&" : "?";
            response.sendRedirect(frontendRedirectUrl + separator + "error=account_locked");
            return;
        }

        user = userRepository.save(user);

        String jwt = jwtService.generateToken(user);
        ResponseCookie cookie = ResponseCookie.from(cookieName, jwt)
                .httpOnly(true)
                .secure(false) // true khi chạy HTTPS production
                .path("/")
                .sameSite("Lax")
                .maxAge(jwtService.getExpirationSeconds())
                .build();

        response.addHeader(HttpHeaders.SET_COOKIE, cookie.toString());
        response.sendRedirect(frontendRedirectUrl);
    }
}
