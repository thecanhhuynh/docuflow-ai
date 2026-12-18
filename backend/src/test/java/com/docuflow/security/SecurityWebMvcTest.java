package com.docuflow.security;

import com.docuflow.cache.TokenBlacklistService;
import com.docuflow.config.SecurityConfig;
import com.docuflow.controller.AdminController;
import com.docuflow.controller.AuthController;
import com.docuflow.controller.GlobalExceptionHandler;
import com.docuflow.controller.JobController;
import com.docuflow.domain.enums.AuthProvider;
import com.docuflow.domain.enums.JobStatus;
import com.docuflow.domain.enums.JobType;
import com.docuflow.domain.enums.Role;
import com.docuflow.domain.enums.UserTier;
import com.docuflow.dto.JobResponse;
import com.docuflow.pojo.Users;
import com.docuflow.repository.UserRepository;
import com.docuflow.service.JobService;
import jakarta.servlet.http.Cookie;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.HttpHeaders;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.oauth2.client.registration.ClientRegistrationRepository;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

import static org.hamcrest.Matchers.containsString;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest(controllers = {
        JobController.class,
        AdminController.class,
        AuthController.class,
        GlobalExceptionHandler.class
})
@Import({SecurityConfig.class, JwtAuthenticationFilter.class, JwtService.class, TokenBlacklistService.class})
class SecurityWebMvcTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private JwtService jwtService;

    @MockitoBean
    private JobService jobService;

    @MockitoBean
    private UserRepository userRepository;

    @MockitoBean
    private OAuth2SuccessHandler oAuth2SuccessHandler;

    @MockitoBean
    private ClientRegistrationRepository clientRegistrationRepository;

    private Users buildUser(Long id, String email, Role role, UserTier tier) {
        Users user = new Users();
        user.setId(id);
        user.setEmail(email);
        user.setFullName("Test " + role.name());
        user.setProvider(AuthProvider.GOOGLE);
        user.setRole(role);
        user.setTier(tier);
        user.setDailyQuotaUsed(1);
        return user;
    }

    @Test
    @DisplayName("Unauthenticated request to /api/jobs returns 401 UNAUTHORIZED JSON")
    void unauthenticatedJobs_returns401() throws Exception {
        mockMvc.perform(get("/api/jobs"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.status").value(401))
                .andExpect(jsonPath("$.error").value("UNAUTHORIZED"));
    }

    @Test
    @DisplayName("Unauthenticated request to /api/auth/me returns 401 UNAUTHORIZED JSON")
    void unauthenticatedAuthMe_returns401() throws Exception {
        mockMvc.perform(get("/api/auth/me"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.error").value("UNAUTHORIZED"));
    }

    @Test
    @WithMockUser(roles = "USER")
    @DisplayName("USER role calling /api/admin/jobs returns 403 FORBIDDEN")
    void userCallingAdminEndpoint_withMockUser_returns403() throws Exception {
        mockMvc.perform(get("/api/admin/jobs"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.status").value(403))
                .andExpect(jsonPath("$.error").value("FORBIDDEN"));
    }

    @Test
    @DisplayName("USER JWT calling /api/admin/jobs returns 403 FORBIDDEN")
    void userJwtCallingAdminEndpoint_returns403() throws Exception {
        Users normalUser = buildUser(10L, "user@docuflow.ai", Role.USER, UserTier.FREE);
        String token = jwtService.generateToken(normalUser);

        mockMvc.perform(get("/api/admin/jobs").cookie(new Cookie("DOCUFLOW_TOKEN", token)))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.error").value("FORBIDDEN"));
    }

    @Test
    @DisplayName("ADMIN JWT calling /api/admin/jobs returns 200 OK")
    void adminJwtCallingAdminEndpoint_returns200() throws Exception {
        Users admin = buildUser(1L, "admin@docuflow.ai", Role.ADMIN, UserTier.PRO);
        String token = jwtService.generateToken(admin);
        JobResponse job = new JobResponse(
                "job-admin-1", "cv.pdf", JobType.CV_SCORING, JobStatus.COMPLETED,
                100, 120L, null, Instant.now(), Instant.now(), null
        );
        when(jobService.getAllJobs(PageRequest.of(0, 20))).thenReturn(new PageImpl<>(List.of(job)));

        mockMvc.perform(get("/api/admin/jobs")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].id").value("job-admin-1"));
    }

    @Test
    @DisplayName("USER accessing another user's job returns 403 FORBIDDEN via GlobalExceptionHandler")
    void userAccessingOtherUsersJob_returns403() throws Exception {
        Users user = buildUser(2L, "other@docuflow.ai", Role.USER, UserTier.FREE);
        String token = jwtService.generateToken(user);
        when(jobService.getJobById("job-of-user-1", 2L, false))
                .thenThrow(new AccessDeniedException("You do not have permission to access this job"));

        mockMvc.perform(get("/api/jobs/job-of-user-1").cookie(new Cookie("DOCUFLOW_TOKEN", token)))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.status").value(403))
                .andExpect(jsonPath("$.error").value("FORBIDDEN"));
    }

    @Test
    @DisplayName("Logout blacklists token and clears cookie; reusing logged-out token returns 401")
    void logout_blacklistsTokenAndSubsequentRequestReturns401() throws Exception {
        Users user = buildUser(5L, "logout@docuflow.ai", Role.USER, UserTier.FREE);
        String token = jwtService.generateToken(user);
        Cookie cookie = new Cookie("DOCUFLOW_TOKEN", token);

        when(userRepository.findById(5L)).thenReturn(Optional.of(user));

        // 1. Before logout -> /api/auth/me returns 200
        mockMvc.perform(get("/api/auth/me").cookie(cookie))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.email").value("logout@docuflow.ai"))
                .andExpect(jsonPath("$.dailyQuotaLimit").value(5));

        // 2. Logout -> 204 No Content + clears cookie (Max-Age=0) + blacklists jti
        mockMvc.perform(post("/api/auth/logout").cookie(cookie))
                .andExpect(status().isNoContent())
                .andExpect(header().string(HttpHeaders.SET_COOKIE, containsString("DOCUFLOW_TOKEN=")))
                .andExpect(header().string(HttpHeaders.SET_COOKIE, containsString("Max-Age=0")));

        // 3. Reusing the exact same token -> 401 Unauthorized
        mockMvc.perform(get("/api/auth/me").cookie(cookie))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.error").value("UNAUTHORIZED"));
    }
}
