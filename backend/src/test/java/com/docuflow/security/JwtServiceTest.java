package com.docuflow.security;

import com.docuflow.domain.enums.Role;
import com.docuflow.domain.enums.UserTier;
import com.docuflow.pojo.Users;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class JwtServiceTest {

    private static final String SECRET = "docuflow-ai-super-secret-jwt-key-minimum-32-chars!";
    private JwtService jwtService;

    @BeforeEach
    void setUp() {
        jwtService = new JwtService(SECRET, 60_000L);
    }

    private Users sampleUser() {
        Users user = new Users();
        user.setId(42L);
        user.setEmail("alice@docuflow.ai");
        user.setFullName("Alice");
        user.setRole(Role.USER);
        user.setTier(UserTier.PRO);
        return user;
    }

    @Test
    void generateAndParse_ShouldContainExpectedClaims() {
        String token = jwtService.generateToken(sampleUser());
        Claims claims = jwtService.parseAndValidate(token);

        assertNotNull(claims.getId());
        assertEquals("alice@docuflow.ai", claims.getSubject());
        assertEquals(42L, claims.get("userId", Number.class).longValue());
        assertEquals("USER", claims.get("role", String.class));
        assertEquals("PRO", claims.get("tier", String.class));
        assertEquals(60L, jwtService.getExpirationSeconds());
    }

    @Test
    void parseAndValidate_TamperedToken_ShouldThrowJwtException() {
        String token = jwtService.generateToken(sampleUser()) + "tampered";
        assertThrows(JwtException.class, () -> jwtService.parseAndValidate(token));
    }

    @Test
    void parseAndValidate_ExpiredToken_ShouldThrowJwtException() {
        JwtService expiredService = new JwtService(SECRET, -1_000L);
        String token = expiredService.generateToken(sampleUser());
        assertThrows(JwtException.class, () -> jwtService.parseAndValidate(token));
    }
}
