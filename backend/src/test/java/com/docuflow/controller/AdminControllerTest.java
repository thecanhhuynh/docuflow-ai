package com.docuflow.controller;

import com.docuflow.cache.TokenBlacklistService;
import com.docuflow.config.SecurityConfig;
import com.docuflow.domain.enums.JobStatus;
import com.docuflow.domain.enums.JobType;
import com.docuflow.domain.enums.Role;
import com.docuflow.domain.enums.UserTier;
import com.docuflow.domain.exception.ResourceNotFoundException;
import com.docuflow.dto.JobResponse;
import com.docuflow.pojo.Users;
import com.docuflow.repository.TokenBlacklistRepository;
import com.docuflow.repository.UserRepository;
import com.docuflow.security.JwtAuthenticationFilter;
import com.docuflow.security.JwtService;
import com.docuflow.security.OAuth2SuccessHandler;
import com.docuflow.service.JobService;
import jakarta.servlet.http.Cookie;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.security.oauth2.client.registration.ClientRegistrationRepository;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

import static org.mockito.ArgumentMatchers.anyString;

import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(controllers = {AdminController.class, GlobalExceptionHandler.class})
@Import({SecurityConfig.class, JwtAuthenticationFilter.class, JwtService.class, TokenBlacklistService.class})
class AdminControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private JwtService jwtService;

    @MockitoBean
    private JobService jobService;

    @MockitoBean
    private UserRepository userRepository;

    @MockitoBean
    private TokenBlacklistRepository tokenBlacklistRepository;

    @MockitoBean
    private OAuth2SuccessHandler oAuth2SuccessHandler;

    @MockitoBean
    private ClientRegistrationRepository clientRegistrationRepository;

    private Cookie adminCookie;
    private Cookie userCookie;

    @BeforeEach
    void setUp() {
        Users admin = new Users();
        admin.setId(1L);
        admin.setEmail("admin@docuflow.ai");
        admin.setRole(Role.ADMIN);
        admin.setTier(UserTier.PRO);
        adminCookie = new Cookie("DOCUFLOW_TOKEN", jwtService.generateToken(admin));

        Users user = new Users();
        user.setId(2L);
        user.setEmail("user@docuflow.ai");
        user.setRole(Role.USER);
        user.setTier(UserTier.FREE);
        when(userRepository.findById(1L)).thenReturn(Optional.of(admin));
        when(userRepository.findById(2L)).thenReturn(Optional.of(user));
        when(tokenBlacklistRepository.findById(anyString())).thenReturn(Optional.empty());
        userCookie = new Cookie("DOCUFLOW_TOKEN", jwtService.generateToken(user));
    }

    @Test
    void getAllJobs_AsAdmin_ShouldUseFixedBackendPageSize() throws Exception {
        JobResponse job = new JobResponse(
                "job-1", "cv.pdf", JobType.CV_SCORING, JobStatus.COMPLETED,
                100, 1500L, null, Instant.now(), Instant.now(), null
        );
        PageRequest fixedPageable = PageRequest.of(0, 15);
        when(jobService.getAllJobs(fixedPageable))
                .thenReturn(new PageImpl<>(List.of(job), fixedPageable, 1));

        mockMvc.perform(get("/api/admin/jobs")
                        .cookie(adminCookie)
                        .param("page", "0")
                        .param("size", "500"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].id").value("job-1"))
                .andExpect(jsonPath("$.size").value(15))
                .andExpect(jsonPath("$.number").value(0))
                .andExpect(jsonPath("$.totalElements").value(1))
                .andExpect(jsonPath("$.totalPages").value(1));
    }

    @Test
    void getAllJobs_NegativePage_ShouldReturn400() throws Exception {
        mockMvc.perform(get("/api/admin/jobs")
                        .cookie(adminCookie)
                        .param("page", "-1"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.error").value("INVALID_ARGUMENT"));

        verifyNoInteractions(jobService);
    }

    @Test
    void getFailedJobs_AsAdmin_ShouldReturn200WithFailedList() throws Exception {
        JobResponse failed = new JobResponse(
                "job-fail-1", "invoice.pdf", JobType.GENERAL_REVIEW, JobStatus.FAILED,
                70, null, "AI timeout", Instant.now(), Instant.now(), null
        );
        when(jobService.getFailedJobs()).thenReturn(List.of(failed));

        mockMvc.perform(get("/api/admin/dlq").cookie(adminCookie))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].id").value("job-fail-1"))
                .andExpect(jsonPath("$[0].status").value("FAILED"))
                .andExpect(jsonPath("$[0].errorMessage").value("AI timeout"));
    }

    @Test
    void getFailedJobs_AsNormalUser_ShouldReturn403() throws Exception {
        mockMvc.perform(get("/api/admin/dlq").cookie(userCookie))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.error").value("FORBIDDEN"));

        verifyNoInteractions(jobService);
    }

    @Test
    void requeueJob_AsAdmin_ShouldReturn202Accepted() throws Exception {
        JobResponse requeued = new JobResponse(
                "job-fail-1", "invoice.pdf", JobType.GENERAL_REVIEW, JobStatus.QUEUED,
                0, null, null, Instant.now(), null, null
        );
        when(jobService.requeueFailedJob("job-fail-1")).thenReturn(requeued);

        mockMvc.perform(post("/api/admin/dlq/job-fail-1/requeue").cookie(adminCookie))
                .andExpect(status().isAccepted())
                .andExpect(jsonPath("$.id").value("job-fail-1"))
                .andExpect(jsonPath("$.status").value("QUEUED"))
                .andExpect(jsonPath("$.progress").value(0));
    }

    @Test
    void requeueJob_WhenNotFailed_ShouldReturn409Conflict() throws Exception {
        when(jobService.requeueFailedJob("job-done-1"))
                .thenThrow(new IllegalStateException("Only FAILED jobs can be requeued"));

        mockMvc.perform(post("/api/admin/dlq/job-done-1/requeue").cookie(adminCookie))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.status").value(409))
                .andExpect(jsonPath("$.error").value("INVALID_STATE"));
    }

    @Test
    void requeueJob_WhenNotFound_ShouldReturn404() throws Exception {
        when(jobService.requeueFailedJob("unknown"))
                .thenThrow(new ResourceNotFoundException("Job not found with id: unknown"));

        mockMvc.perform(post("/api/admin/dlq/unknown/requeue").cookie(adminCookie))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404))
                .andExpect(jsonPath("$.error").value("RESOURCE_NOT_FOUND"));
    }

    @Test
    void requeueJob_AsNormalUser_ShouldReturn403() throws Exception {
        mockMvc.perform(post("/api/admin/dlq/job-fail-1/requeue").cookie(userCookie))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.error").value("FORBIDDEN"));

        verifyNoInteractions(jobService);
    }
}
