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
import com.docuflow.domain.enums.UserStatus;
import com.docuflow.domain.enums.UserTier;
import com.docuflow.domain.exception.AccountLockedException;
import com.docuflow.domain.exception.TooManyLoginAttemptsException;
import com.docuflow.dto.JobResponse;
import com.docuflow.dto.LoginRequest;
import com.docuflow.dto.RegisterRequest;
import com.docuflow.dto.UserMeResponse;
import com.docuflow.pojo.TokenBlacklist;
import com.docuflow.pojo.Users;
import com.docuflow.repository.TokenBlacklistRepository;
import com.docuflow.repository.UserRepository;
import com.docuflow.service.AuthService;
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
import org.springframework.http.MediaType;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.oauth2.client.registration.ClientRegistrationRepository;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import tools.jackson.databind.ObjectMapper;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

import static org.hamcrest.Matchers.containsString;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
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

    @Autowired
    private ObjectMapper objectMapper;

    @MockitoBean
    private JobService jobService;

    @MockitoBean
    private AuthService authService;

    @MockitoBean
    private UserRepository userRepository;

    @MockitoBean
    private TokenBlacklistRepository tokenBlacklistRepository;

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
        user.setStatus(UserStatus.ACTIVE);
        user.setTier(tier);
        user.setDailyQuotaUsed(1);
        return user;
    }

    private UserMeResponse buildMeResponse(Users user, int dailyQuotaLimit) {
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
                dailyQuotaLimit,
                isPro ? 50_000 : 15_000,
                isPro ? 10 : 2,
                isPro ? 10 : 2
        );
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
        when(userRepository.findById(10L)).thenReturn(Optional.of(normalUser));
        when(tokenBlacklistRepository.findById(anyString())).thenReturn(Optional.empty());
        String token = jwtService.generateToken(normalUser);

        mockMvc.perform(get("/api/admin/jobs").cookie(new Cookie("DOCUFLOW_TOKEN", token)))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.error").value("FORBIDDEN"));
    }

    @Test
    @DisplayName("ADMIN JWT calling /api/admin/jobs returns 200 OK")
    void adminJwtCallingAdminEndpoint_returns200() throws Exception {
        Users admin = buildUser(1L, "admin@docuflow.ai", Role.ADMIN, UserTier.PRO);
        when(userRepository.findById(1L)).thenReturn(Optional.of(admin));
        when(tokenBlacklistRepository.findById(anyString())).thenReturn(Optional.empty());
        String token = jwtService.generateToken(admin);
        JobResponse job = new JobResponse(
                "job-admin-1", "cv.pdf", JobType.CV_SCORING, JobStatus.COMPLETED,
                100, 120L, null, Instant.now(), Instant.now(), null
        );
        when(jobService.getAllJobs(PageRequest.of(0, 15))).thenReturn(new PageImpl<>(List.of(job)));

        mockMvc.perform(get("/api/admin/jobs")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].id").value("job-admin-1"));
    }

    @Test
    @DisplayName("USER accessing another user's job returns 403 FORBIDDEN via GlobalExceptionHandler")
    void userAccessingOtherUsersJob_returns403() throws Exception {
        Users user = buildUser(2L, "other@docuflow.ai", Role.USER, UserTier.FREE);
        when(userRepository.findById(2L)).thenReturn(Optional.of(user));
        when(tokenBlacklistRepository.findById(anyString())).thenReturn(Optional.empty());
        String token = jwtService.generateToken(user);
        when(jobService.getJobById("job-of-user-1", 2L, false))
                .thenThrow(new AccessDeniedException("You do not have permission to access this job"));

        mockMvc.perform(get("/api/jobs/job-of-user-1").cookie(new Cookie("DOCUFLOW_TOKEN", token)))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.status").value(403))
                .andExpect(jsonPath("$.error").value("FORBIDDEN"));
    }

    @Test
    @DisplayName("LOCKED user with valid JWT is blocked immediately with 403 ACCOUNT_LOCKED")
    void lockedUserJwt_returns403AccountLockedImmediately() throws Exception {
        Users lockedUser = buildUser(9L, "locked@docuflow.ai", Role.USER, UserTier.FREE);
        lockedUser.setStatus(UserStatus.LOCKED);
        when(userRepository.findById(9L)).thenReturn(Optional.of(lockedUser));
        when(tokenBlacklistRepository.findById(anyString())).thenReturn(Optional.empty());
        String token = jwtService.generateToken(lockedUser);

        mockMvc.perform(get("/api/jobs").cookie(new Cookie("DOCUFLOW_TOKEN", token)))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.status").value(403))
                .andExpect(jsonPath("$.error").value("ACCOUNT_LOCKED"));
    }

    @Test
    @DisplayName("Logout blacklists token persistently and clears cookie; reusing logged-out token returns 401")
    void logout_blacklistsTokenAndSubsequentRequestReturns401() throws Exception {
        Users user = buildUser(5L, "logout@docuflow.ai", Role.USER, UserTier.FREE);
        String token = jwtService.generateToken(user);
        Cookie cookie = new Cookie("DOCUFLOW_TOKEN", token);

        Map<String, TokenBlacklist> store = new ConcurrentHashMap<>();
        when(tokenBlacklistRepository.save(any(TokenBlacklist.class))).thenAnswer(inv -> {
            TokenBlacklist tb = inv.getArgument(0);
            store.put(tb.getJti(), tb);
            return tb;
        });
        when(tokenBlacklistRepository.findById(anyString())).thenAnswer(inv ->
                Optional.ofNullable(store.get(inv.getArgument(0)))
        );
        when(userRepository.findById(5L)).thenReturn(Optional.of(user));
        when(authService.getMe(5L)).thenReturn(buildMeResponse(user, 5));

        mockMvc.perform(get("/api/auth/me").cookie(cookie))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.email").value("logout@docuflow.ai"))
                .andExpect(jsonPath("$.dailyQuotaLimit").value(5));

        mockMvc.perform(post("/api/auth/logout").cookie(cookie))
                .andExpect(status().isNoContent())
                .andExpect(header().string(HttpHeaders.SET_COOKIE, containsString("DOCUFLOW_TOKEN=")))
                .andExpect(header().string(HttpHeaders.SET_COOKIE, containsString("Max-Age=0")));

        mockMvc.perform(get("/api/auth/me").cookie(cookie))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.error").value("UNAUTHORIZED"));
    }

    @Test
    @DisplayName("POST /api/auth/register creates LOCAL user, returns 201 and sets HttpOnly JWT cookie")
    void register_validRequest_returns201AndSetsCookie() throws Exception {
        RegisterRequest req = new RegisterRequest("new@docuflow.ai", "Password123!", "New User");
        Users created = buildUser(20L, "new@docuflow.ai", Role.USER, UserTier.FREE);
        created.setProvider(AuthProvider.LOCAL);
        created.setDailyQuotaUsed(0);

        when(authService.register(any(RegisterRequest.class))).thenReturn(created);
        when(authService.toUserMeResponse(created)).thenReturn(buildMeResponse(created, 5));

        mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isCreated())
                .andExpect(header().string(HttpHeaders.SET_COOKIE, containsString("DOCUFLOW_TOKEN=")))
                .andExpect(header().string(HttpHeaders.SET_COOKIE, containsString("HttpOnly")))
                .andExpect(jsonPath("$.email").value("new@docuflow.ai"))
                .andExpect(jsonPath("$.maxInputChars").value(15000));
    }

    @Test
    @DisplayName("POST /api/auth/login returns 200 and sets cookie when credentials are valid")
    void login_validRequest_returns200AndSetsCookie() throws Exception {
        LoginRequest req = new LoginRequest("local@docuflow.ai", "Password123!");
        Users user = buildUser(21L, "local@docuflow.ai", Role.USER, UserTier.PRO);
        user.setProvider(AuthProvider.LOCAL);

        when(authService.login(any(LoginRequest.class))).thenReturn(user);
        when(authService.toUserMeResponse(user)).thenReturn(buildMeResponse(user, 100));

        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isOk())
                .andExpect(header().string(HttpHeaders.SET_COOKIE, containsString("DOCUFLOW_TOKEN=")))
                .andExpect(jsonPath("$.tier").value("PRO"))
                .andExpect(jsonPath("$.maxConcurrentJobs").value(10));
    }

    @Test
    @DisplayName("POST /api/auth/login returns 401 INVALID_CREDENTIALS on wrong password")
    void login_wrongPassword_returns401() throws Exception {
        LoginRequest req = new LoginRequest("local@docuflow.ai", "WrongPass");
        when(authService.login(any(LoginRequest.class)))
                .thenThrow(new BadCredentialsException("Email hoặc mật khẩu không đúng"));

        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.status").value(401))
                .andExpect(jsonPath("$.error").value("INVALID_CREDENTIALS"));
    }

    @Test
    @DisplayName("POST /api/auth/login returns 423 LOCKED on brute-force lockout")
    void login_bruteForce_returns423() throws Exception {
        LoginRequest req = new LoginRequest("local@docuflow.ai", "WrongPass");
        when(authService.login(any(LoginRequest.class)))
                .thenThrow(new TooManyLoginAttemptsException("Tài khoản tạm khóa 15 phút"));

        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isLocked())
                .andExpect(jsonPath("$.status").value(423))
                .andExpect(jsonPath("$.error").value("TOO_MANY_LOGIN_ATTEMPTS"));
    }

    @Test
    @DisplayName("POST /api/auth/login returns 403 ACCOUNT_LOCKED when admin locked account")
    void login_lockedAccount_returns403() throws Exception {
        LoginRequest req = new LoginRequest("locked@docuflow.ai", "Password123!");
        when(authService.login(any(LoginRequest.class)))
                .thenThrow(new AccountLockedException("Tài khoản của bạn đã bị khóa"));

        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.status").value(403))
                .andExpect(jsonPath("$.error").value("ACCOUNT_LOCKED"));
    }
}
