package tn.health.auth.service;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.test.util.ReflectionTestUtils;
import tn.health.auth.model.RefreshToken;
import tn.health.auth.model.UserAccount;
import tn.health.auth.model.UserRole;
import tn.health.auth.repo.RefreshTokenRepository;
import tn.health.auth.repo.UserAccountRepository;

import java.time.Instant;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.*;

class AuthServiceTest {

    private UserAccountRepository users;
    private RefreshTokenRepository refreshTokens;
    private PasswordEncoder passwordEncoder;
    private JwtEncoder jwtEncoder;
    private AuthService service;
    private UserAccount user;

    @BeforeEach
    void setUp() {
        users = mock(UserAccountRepository.class);
        refreshTokens = mock(RefreshTokenRepository.class);
        passwordEncoder = mock(PasswordEncoder.class);
        jwtEncoder = mock(JwtEncoder.class);
        service = new AuthService(users, refreshTokens, passwordEncoder, jwtEncoder);
        ReflectionTestUtils.setField(service, "accessTtlSeconds", 900L);
        ReflectionTestUtils.setField(service, "refreshTtlSeconds", 604800L);
        ReflectionTestUtils.setField(service, "maxFailures", 5);
        ReflectionTestUtils.setField(service, "lockSeconds", 900L);
        ReflectionTestUtils.setField(service, "keyId", "test-key");
        user = new UserAccount();
        user.setUsername("p001");
        user.setPasswordHash("bcrypt-hash");
        user.setRole(UserRole.PATIENT);
        user.setPatientId("P001");
        when(users.findByUsername("p001")).thenReturn(Optional.of(user));
        when(users.save(any(UserAccount.class))).thenAnswer(invocation -> invocation.getArgument(0));
        when(refreshTokens.save(any(RefreshToken.class))).thenAnswer(invocation -> invocation.getArgument(0));
        when(jwtEncoder.encode(any(JwtEncoderParameters.class))).thenReturn(
                Jwt.withTokenValue("signed-access-token").header("alg", "RS256").subject("p001").build());
    }

    @Test
    void validLoginReturnsAccessTokenAndOnlyPersistsRefreshHash() {
        when(passwordEncoder.matches("demo-password", "bcrypt-hash")).thenReturn(true);

        AuthService.LoginResult result = service.login("P001", "demo-password");

        assertEquals("signed-access-token", result.accessToken());
        assertNotNull(result.refreshToken());
        verify(refreshTokens).save(argThat(token ->
                token.getTokenHash().length() == 64 && !token.getTokenHash().equals(result.refreshToken())));
    }

    @Test
    void invalidLoginIsRejectedAndLocksAccountAfterFiveFailures() {
        when(passwordEncoder.matches(anyString(), anyString())).thenReturn(false);

        for (int attempt = 0; attempt < 5; attempt++) {
            assertThrows(BadCredentialsException.class, () -> service.login("P001", "wrong"));
        }

        assertNotNull(user.getLockedUntil());
        assertTrue(user.getLockedUntil().isAfter(Instant.now()));
        assertThrows(BadCredentialsException.class, () -> service.login("P001", "demo-password"));
    }

    @Test
    void refreshRotatesTokenAndRevokesThePreviousOne() {
        when(passwordEncoder.matches("demo-password", "bcrypt-hash")).thenReturn(true);
        AuthService.LoginResult first = service.login("P001", "demo-password");
        ArgumentCaptor<RefreshToken> captor = ArgumentCaptor.forClass(RefreshToken.class);
        verify(refreshTokens).save(captor.capture());
        RefreshToken oldToken = captor.getValue();
        when(refreshTokens.findByTokenHashForUpdate(anyString())).thenReturn(Optional.of(oldToken));

        AuthService.LoginResult second = service.refresh(first.refreshToken());

        assertNotEquals(first.refreshToken(), second.refreshToken());
        assertNotNull(oldToken.getRevokedAt());
        verify(refreshTokens, times(3)).save(any(RefreshToken.class));
    }

    @Test
    void expiredRefreshTokenIsRejected() {
        RefreshToken expired = new RefreshToken();
        expired.setUser(user);
        expired.setExpiresAt(Instant.now().minusSeconds(1));
        when(refreshTokens.findByTokenHashForUpdate(anyString())).thenReturn(Optional.of(expired));

        assertThrows(BadCredentialsException.class, () -> service.refresh("expired-token"));
    }
}
