package com.banking.platform.auth;

import com.banking.platform.auth.dto.TokenResponse;
import com.banking.platform.audit.AuditService;
import io.jsonwebtoken.Claims;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
public class AuthService {

    private final AuthenticationManager authenticationManager;
    private final JwtService jwtService;
    private final UserRepository userRepository;
    private final AuditService auditService;

    public AuthService(AuthenticationManager authenticationManager, JwtService jwtService, UserRepository userRepository, AuditService auditService) {
        this.authenticationManager = authenticationManager;
        this.jwtService = jwtService;
        this.userRepository = userRepository;
        this.auditService = auditService;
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
        User user = userRepository.findByUsername(claims.getSubject())
                .filter(candidate -> candidate.getStatus() == UserStatus.ACTIVE)
                .orElseThrow(() -> new InvalidTokenException("Refresh token user is not active"));
        Authentication authentication = new UsernamePasswordAuthenticationToken(
                user.getUsername(),
                null,
                List.of(new SimpleGrantedAuthority("ROLE_" + user.getRole().name()))
        );
        auditService.logAs(user.getUsername(), "AUTH_REFRESH", "USER", user.getUsername(), "Refresh token rotated");
        // TODO store refresh token identifiers in Redis so logout and revocation survive token theft.
        return tokensFor(authentication);
    }

    private TokenResponse tokensFor(Authentication authentication) {
        return new TokenResponse(
                jwtService.createAccessToken(authentication),
                jwtService.createRefreshToken(authentication),
                "Bearer",
                15 * 60
        );
    }
}
