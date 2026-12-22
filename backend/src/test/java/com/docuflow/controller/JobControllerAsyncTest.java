package com.docuflow.controller;

import com.docuflow.cache.TokenBlacklistService;
import com.docuflow.config.SecurityConfig;
import com.docuflow.domain.enums.JobStatus;
import com.docuflow.domain.enums.JobType;
import com.docuflow.domain.enums.Role;
import com.docuflow.domain.enums.UserTier;
import com.docuflow.dto.CreateJobRequest;
import com.docuflow.dto.JobResponse;
import com.docuflow.pojo.Users;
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
import org.springframework.http.MediaType;
import org.springframework.security.oauth2.client.registration.ClientRegistrationRepository;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import tools.jackson.databind.ObjectMapper;

import java.time.Instant;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(controllers = {JobController.class, GlobalExceptionHandler.class})
@Import({SecurityConfig.class, JwtAuthenticationFilter.class, JwtService.class, TokenBlacklistService.class})
@TestPropertySource(properties = "app.mode.async-enabled=true")
class JobControllerAsyncTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private JwtService jwtService;

    @MockitoBean
    private JobService jobService;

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
        user.setTier(UserTier.PRO);
        String token = jwtService.generateToken(user);
        userCookie = new Cookie("DOCUFLOW_TOKEN", token);
    }

    @Test
    void createJob_WhenAsyncEnabled_ShouldReturn202AcceptedAndCallCreateJobAsync() throws Exception {
        CreateJobRequest request = new CreateJobRequest(
                "resume.pdf",
                "Java Spring Boot developer with 3 years experience in backend",
                JobType.CV_SCORING
        );
        JobResponse queuedResponse = new JobResponse(
                "job-async-1",
                "resume.pdf",
                JobType.CV_SCORING,
                JobStatus.QUEUED,
                0,
                null,
                null,
                Instant.now(),
                null,
                null
        );
        when(jobService.createJobAsync(eq(1L), any(CreateJobRequest.class))).thenReturn(queuedResponse);

        mockMvc.perform(post("/api/jobs")
                        .cookie(userCookie)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isAccepted())
                .andExpect(jsonPath("$.id").value("job-async-1"))
                .andExpect(jsonPath("$.status").value("QUEUED"))
                .andExpect(jsonPath("$.progress").value(0));

        verify(jobService).createJobAsync(eq(1L), any(CreateJobRequest.class));
        verify(jobService, never()).createJobSync(any(), any());
    }
}
