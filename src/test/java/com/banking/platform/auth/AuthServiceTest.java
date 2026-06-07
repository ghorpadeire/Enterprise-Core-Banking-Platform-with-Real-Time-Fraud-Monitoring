package com.banking.platform.auth;

import com.banking.platform.audit.AuditService;
import org.junit.jupiter.api.Test;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class AuthServiceTest {

    AuthenticationManager authenticationManager = mock(AuthenticationManager.class);
    JwtService jwtService = mock(JwtService.class);
    UserRepository userRepository = mock(UserRepository.class);
    AuditService auditService = mock(AuditService.class);
    AuthService authService = new AuthService(authenticationManager, jwtService, userRepository, auditService);

    @Test
    void loginAuditsAuthenticatedUsernameInsteadOfSystemActor() {
        Authentication authentication = UsernamePasswordAuthenticationToken.authenticated("admin", null, java.util.List.of());
        when(authenticationManager.authenticate(any())).thenReturn(authentication);
        when(jwtService.createAccessToken(authentication)).thenReturn("access");
        when(jwtService.createRefreshToken(authentication)).thenReturn("refresh");

        authService.login("admin", "password");

        verify(auditService).logAs("admin", "AUTH_LOGIN", "USER", "admin", "JWT login succeeded");
    }

    @Test
    void failedLoginIsAuditedBeforeAuthenticationErrorIsReturned() {
        when(authenticationManager.authenticate(any())).thenThrow(new BadCredentialsException("bad credentials"));

        assertThatThrownBy(() -> authService.login("unknown", "wrong"))
                .isInstanceOf(BadCredentialsException.class);

        verify(auditService).logAs("unknown", "AUTH_LOGIN_FAILED", "USER", "unknown", "JWT login failed");
    }

    @Test
    void invalidRefreshTokenIsRejectedAsInvalidToken() {
        when(jwtService.parse("invalid")).thenThrow(new IllegalArgumentException("bad token"));

        assertThatThrownBy(() -> authService.refresh("invalid"))
                .isInstanceOf(InvalidTokenException.class)
                .hasMessage("Refresh token is invalid or expired");
    }
}
