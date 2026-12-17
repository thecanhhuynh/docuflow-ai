package com.docuflow.security;


import com.docuflow.cache.TokenBlacklistService;
import com.docuflow.domain.enums.Role;
import com.docuflow.domain.enums.UserTier;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtException;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpHeaders;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.time.Instant;
import java.util.List;

@Component
public class JwtAuthenticationFilter extends OncePerRequestFilter {
    private final JwtService jwtService;
    private final TokenBlacklistService blacklistService;
    private final String cookieName;

    public JwtAuthenticationFilter(JwtService jwtService,
                                   TokenBlacklistService blacklistService,
                                   @Value("${app.jwt.cookie-name:DOCUFLOW_TOKEN}") String cookieName){
        this.jwtService = jwtService;
        this.blacklistService = blacklistService;
        this.cookieName = cookieName;
    }

    public String extractToken(HttpServletRequest request){
        if (request == null)
            return null;
        if (request.getCookies() != null) {
            for (Cookie c : request.getCookies()) {
                if (c.getName().equals(cookieName))
                    return c.getValue();

            }
        }

        String authHeader = request.getHeader(HttpHeaders.AUTHORIZATION);
        if (authHeader != null && authHeader.startsWith("Bearer ")) {
            return authHeader.substring(7);
        }
        return null;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain filterChain) throws ServletException, IOException {
        String token = extractToken(request);
        if (token != null && !token.isBlank()){
            try {
                Claims claims= jwtService.parseAndValidate(token);
                String jti = claims.getId();
                if (!blacklistService.isBlacklisted(jti)){
                    Long userId = claims.get("userId", Number.class).longValue();
                    String email = claims.getSubject();
                    Role role = Role.valueOf(claims.get("role", String.class));
                    UserTier tier = UserTier.valueOf(claims.get("tier", String.class));
                    Instant expiresAt = claims.getExpiration().toInstant();
                    UserPrincipal principal = new UserPrincipal(userId,email,role,tier, jti,expiresAt);

                    var authorities = List.of(new SimpleGrantedAuthority("ROLE_" + role.name()));
                    var auth = new UsernamePasswordAuthenticationToken(principal, null, authorities);
                    SecurityContextHolder.getContext().setAuthentication(auth);
                }
            }
            catch (JwtException | IllegalArgumentException ex){
                SecurityContextHolder.clearContext();
            }
        }

        filterChain.doFilter(request, response);
    }
}
