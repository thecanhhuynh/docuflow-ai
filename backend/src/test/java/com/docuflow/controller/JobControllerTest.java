package com.docuflow.controller;

import com.docuflow.cache.TokenBlacklistService;
import com.docuflow.config.SecurityConfig;
import com.docuflow.domain.enums.JobStatus;
import com.docuflow.domain.enums.JobType;
import com.docuflow.domain.enums.Role;
import com.docuflow.domain.enums.UserTier;
import com.docuflow.domain.exception.QuotaExceededException;
import com.docuflow.domain.exception.ResourceNotFoundException;
import com.docuflow.dto.CreateJobRequest;
import com.docuflow.dto.JobReportResponse;
import com.docuflow.dto.JobResponse;
import com.docuflow.dto.JobStatsResponse;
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
import org.springframework.http.MediaType;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.oauth2.client.registration.ClientRegistrationRepository;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import tools.jackson.databind.ObjectMapper;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest(controllers = {JobController.class, GlobalExceptionHandler.class})
@Import({SecurityConfig.class, JwtAuthenticationFilter.class, JwtService.class, TokenBlacklistService.class})
@TestPropertySource(properties = "app.mode.async-enabled=false")
class JobControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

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

    private Cookie userCookie;

    @BeforeEach
    void setUp() {
        Users user = new Users();
        user.setId(1L);
        user.setEmail("user@docuflow.ai");
        user.setRole(Role.USER);
        user.setTier(UserTier.FREE);
        when(userRepository.findById(1L)).thenReturn(Optional.of(user));
        when(tokenBlacklistRepository.findById(anyString())).thenReturn(Optional.empty());
        String token = jwtService.generateToken(user);
        userCookie = new Cookie("DOCUFLOW_TOKEN", token);
    }

    private JobResponse sampleResponse() {
        return new JobResponse(
                "job-1",
                "resume.pdf",
                JobType.CV_SCORING,
                JobStatus.COMPLETED,
                100,
                120L,
                null,
                Instant.now(),
                Instant.now(),
                new JobReportResponse(88, "Good CV", "{}", Instant.now())
        );
    }

    @Test
    void createJob_ValidRequest_ShouldReturn200() throws Exception {
        CreateJobRequest request = new CreateJobRequest(
                "resume.pdf",
                "Java Spring Boot developer with 3 years experience in backend",
                JobType.CV_SCORING
        );
        when(jobService.createJobSync(eq(1L), any(CreateJobRequest.class))).thenReturn(sampleResponse());

        mockMvc.perform(post("/api/jobs")
                        .cookie(userCookie)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value("job-1"))
                .andExpect(jsonPath("$.status").value("COMPLETED"))
                .andExpect(jsonPath("$.report.score").value(88));
    }

    @Test
    void createJob_InvalidRequest_ShouldReturn400WithValidationError() throws Exception {
        CreateJobRequest invalid = new CreateJobRequest("", "too short", null);

        mockMvc.perform(post("/api/jobs")
                        .cookie(userCookie)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(invalid)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.error").value("VALIDATION_ERROR"));

        verifyNoInteractions(jobService);
    }

    @Test
    void createJob_QuotaExceeded_ShouldReturn429() throws Exception {
        CreateJobRequest request = new CreateJobRequest(
                "resume.pdf",
                "Java Spring Boot developer with 3 years experience in backend",
                JobType.CV_SCORING
        );
        when(jobService.createJobSync(eq(1L), any(CreateJobRequest.class)))
                .thenThrow(new QuotaExceededException("Daily quota exceeded (5 jobs/day)"));

        mockMvc.perform(post("/api/jobs")
                        .cookie(userCookie)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isTooManyRequests())
                .andExpect(jsonPath("$.status").value(429))
                .andExpect(jsonPath("$.error").value("QUOTA_EXCEEDED"));
    }

    @Test
    void getJobs_ShouldUseFixedBackendPageSizeAndReturnMetadata() throws Exception {
        PageRequest fixedPageable = PageRequest.of(0, 12);
        when(jobService.getJobByUserId(eq(1L), eq(JobStatus.COMPLETED), eq(fixedPageable)))
                .thenReturn(new PageImpl<>(List.of(sampleResponse()), fixedPageable, 1));

        mockMvc.perform(get("/api/jobs")
                        .cookie(userCookie)
                        .param("status", "COMPLETED")
                        .param("page", "0")
                        .param("size", "999"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].id").value("job-1"))
                .andExpect(jsonPath("$.size").value(12))
                .andExpect(jsonPath("$.number").value(0))
                .andExpect(jsonPath("$.totalElements").value(1))
                .andExpect(jsonPath("$.totalPages").value(1));
    }

    @Test
    void getJobs_NegativePage_ShouldReturn400() throws Exception {
        mockMvc.perform(get("/api/jobs")
                        .cookie(userCookie)
                        .param("page", "-1"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.error").value("INVALID_ARGUMENT"));

        verifyNoInteractions(jobService);
    }

    @Test
    void getJobDetail_NotFound_ShouldReturn404() throws Exception {
        when(jobService.getJobById("unknown", 1L, false))
                .thenThrow(new ResourceNotFoundException("Job not found with id: unknown"));

        mockMvc.perform(get("/api/jobs/unknown").cookie(userCookie))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404))
                .andExpect(jsonPath("$.error").value("RESOURCE_NOT_FOUND"));
    }

    @Test
    void getJobDetail_OtherUsersJob_ShouldReturn403() throws Exception {
        when(jobService.getJobById("other-job", 1L, false))
                .thenThrow(new AccessDeniedException("You do not have permission to access this job"));

        mockMvc.perform(get("/api/jobs/other-job").cookie(userCookie))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.status").value(403))
                .andExpect(jsonPath("$.error").value("FORBIDDEN"));
    }

    @Test
    void getStats_ShouldReturn200() throws Exception {
        JobStatsResponse stats = new JobStatsResponse(
                Map.of(JobType.CV_SCORING, 3L),
                Map.of(JobType.CV_SCORING, 85.0),
                85.0,
                150L
        );
        when(jobService.getStatsByUser(1L)).thenReturn(stats);

        mockMvc.perform(get("/api/jobs/stats").cookie(userCookie))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.overallAverageScore").value(85.0))
                .andExpect(jsonPath("$.estimatedTimeMs").value(150));
    }

    @Test
    void deleteJob_ShouldReturn204() throws Exception {
        doNothing().when(jobService).deleteJob("job-1", 1L, false);

        mockMvc.perform(delete("/api/jobs/job-1").cookie(userCookie))
                .andExpect(status().isNoContent());

        verify(jobService).deleteJob("job-1", 1L, false);
    }
}
