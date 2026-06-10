package com.banking.platform.auth;

import com.banking.platform.auth.dto.TokenResponse;
import com.banking.platform.audit.AuditService;
import io.jsonwebtoken.Claims;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.util.List;
import java.util.UUID;

@Service
public class AuthService {

    private final AuthenticationManager authenticationManager;
    private final JwtService jwtService;
    private final UserRepository userRepository;
    private final AuditService auditService;
    private final RedisTemplate<String, String> redisTemplate;

    public AuthService(AuthenticationManager authenticationManager, 
                       JwtService jwtService, 
                       UserRepository userRepository, 
                       AuditService auditService,
                       RedisTemplate<String, String> redisTemplate) {
        this.authenticationManager = authenticationManager;
        this.jwtService = jwtService;
        this.userRepository = userRepository;
        this.auditService = auditService;
        this.redisTemplate = redisTemplate;
    }

    public TokenResponse login(String username, String password) {
        try {
            Authentication authentication = authenticationManager.authenticate(new UsernamePasswordAuthenticationToken(username, password));
            auditService.logAs(authentication.getName(), "AUTH_LOGIN", "USER", username, "JWT login succeeded");
            return tokensFor(authentication);
        } catch (AuthenticationException exception) {
            auditService.logAs(username, "AUTH_LOGIN_FAILED", "USER", username, "JWT login failed");
            throw exception;
        }
    }

    public TokenResponse refresh(String refreshToken) {
        Claims claims;
        try {
            claims = jwtService.parse(refreshToken);
        } catch (RuntimeException exception) {
            throw new InvalidTokenException("Refresh token is invalid or expired", exception);
        }
        if (!"refresh".equals(claims.get("type", String.class))) {
            throw new InvalidTokenException("Refresh token is required");
        }
        
        String username = claims.getSubject();
        String jti = claims.get("jti", String.class);
        if (jti == null) {
            throw new InvalidTokenException("Refresh token does not contain a unique identifier");
        }

        String key = "refresh_token:" + username + ":" + jti;
        Boolean exists = redisTemplate.hasKey(key);
        if (exists == null || !exists) {
            auditService.logAs(username, "AUTH_REFRESH_REVOKED", "USER", username, "Attempted token rotation with blacklisted/revoked token");
            throw new InvalidTokenException("Refresh token is revoked, inactive, or already rotated");
        }

        // Revoke the old token immediately to prevent replay attacks (token rotation pattern)
        redisTemplate.delete(key);

        User user = userRepository.findByUsername(username)
                .filter(candidate -> candidate.getStatus() == UserStatus.ACTIVE)
                .orElseThrow(() -> new InvalidTokenException("Refresh token user is not active"));
        Authentication authentication = new UsernamePasswordAuthenticationToken(
                user.getUsername(),
                null,
                List.of(new SimpleGrantedAuthority("ROLE_" + user.getRole().name()))
        );
        auditService.logAs(user.getUsername(), "AUTH_REFRESH", "USER", user.getUsername(), "Refresh token rotated");
        return tokensFor(authentication);
    }

    public void logout(String refreshToken) {
        try {
            Claims claims = jwtService.parse(refreshToken);
            String username = claims.getSubject();
            String jti = claims.get("jti", String.class);
            if (jti != null) {
                String key = "refresh_token:" + username + ":" + jti;
                redisTemplate.delete(key);
            }
            auditService.logAs(username, "AUTH_LOGOUT", "USER", username, "User logged out successfully");
        } catch (RuntimeException exception) {
            throw new InvalidTokenException("Invalid token during logout", exception);
        }
    }

    private TokenResponse tokensFor(Authentication authentication) {
        String jti = UUID.randomUUID().toString();
        
        // Save token to Redis
        String key = "refresh_token:" + authentication.getName() + ":" + jti;
        redisTemplate.opsForValue().set(key, "active", Duration.ofDays(jwtService.getRefreshTokenDays()));

        return new TokenResponse(
                jwtService.createAccessToken(authentication),
                jwtService.createRefreshToken(authentication, jti),
                "Bearer",
                15 * 60
        );
    }
}
