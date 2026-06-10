package com.banking.platform.auth;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.stereotype.Service;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Date;
import java.util.Map;

@Service
public class JwtService {

    private final String issuer;
    private final SecretKey key;
    private final long accessTokenMinutes;
    private final long refreshTokenDays;

    public JwtService(@Value("${banking.jwt.issuer}") String issuer,
                      @Value("${banking.jwt.secret}") String secret,
                      @Value("${banking.jwt.access-token-minutes}") long accessTokenMinutes,
                      @Value("${banking.jwt.refresh-token-days}") long refreshTokenDays) {
        this.issuer = issuer;
        // TODO load JWT signing material from a production secret manager instead of plain configuration.
        this.key = Keys.hmacShaKeyFor(secret.getBytes(StandardCharsets.UTF_8));
        this.accessTokenMinutes = accessTokenMinutes;
        this.refreshTokenDays = refreshTokenDays;
    }

    public String createAccessToken(Authentication authentication) {
        String role = authentication.getAuthorities().stream()
                .map(GrantedAuthority::getAuthority)
                .filter(authority -> authority.startsWith("ROLE_"))
                .findFirst()
                .orElse("ROLE_CUSTOMER");
        return createToken(authentication.getName(), Map.of("role", role, "type", "access"), Instant.now().plus(accessTokenMinutes, ChronoUnit.MINUTES));
    }

    public String createRefreshToken(Authentication authentication, String jti) {
        return createToken(authentication.getName(), Map.of("type", "refresh", "jti", jti), Instant.now().plus(refreshTokenDays, ChronoUnit.DAYS));
    }

    public long getRefreshTokenDays() {
        return refreshTokenDays;
    }


    public Claims parse(String token) {
        return Jwts.parser()
                .verifyWith(key)
                .requireIssuer(issuer)
                .build()
                .parseSignedClaims(token)
                .getPayload();
    }

    private String createToken(String subject, Map<String, Object> claims, Instant expiresAt) {
        return Jwts.builder()
                .issuer(issuer)
                .subject(subject)
                .claims(claims)
                .issuedAt(Date.from(Instant.now()))
                .expiration(Date.from(expiresAt))
                .signWith(key)
                .compact();
    }
}
