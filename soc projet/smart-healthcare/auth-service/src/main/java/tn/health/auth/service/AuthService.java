package tn.health.auth.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.oauth2.jose.jws.SignatureAlgorithm;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tn.health.auth.model.RefreshToken;
import tn.health.auth.model.UserAccount;
import tn.health.auth.repo.RefreshTokenRepository;
import tn.health.auth.repo.UserAccountRepository;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.time.Instant;
import java.util.Base64;
import java.util.List;
import java.util.UUID;

@Service
@RequiredArgsConstructor
@Slf4j
public class AuthService {

    private static final SecureRandom RANDOM = new SecureRandom();
    private final UserAccountRepository users;
    private final RefreshTokenRepository refreshTokens;
    private final PasswordEncoder passwordEncoder;
    private final JwtEncoder jwtEncoder;

    @Value("${jwt.access-ttl-seconds}")
    private long accessTtlSeconds;
    @Value("${jwt.refresh-ttl-seconds}")
    private long refreshTtlSeconds;
    @Value("${auth.login.max-failures:5}")
    private int maxFailures;
    @Value("${auth.login.lock-seconds:900}")
    private long lockSeconds;
    @Value("${jwt.key-id}")
    private String keyId;

    @Transactional(noRollbackFor = BadCredentialsException.class)
    public LoginResult login(String username, String password) {
        String normalizedUsername = username == null ? "" : username.trim().toLowerCase(java.util.Locale.ROOT);
        UserAccount user = users.findByUsername(normalizedUsername).orElse(null);
        Instant now = Instant.now();
        if (user == null || (user.getLockedUntil() != null && user.getLockedUntil().isAfter(now))) {
            log.warn("audit.auth.login.failed subject={} at={}", normalizedUsername, now);
            throw new BadCredentialsException("Invalid credentials");
        }
        if (!passwordEncoder.matches(password == null ? "" : password, user.getPasswordHash())) {
            user.setFailedAttempts(user.getFailedAttempts() + 1);
            if (user.getFailedAttempts() >= maxFailures) {
                user.setFailedAttempts(0);
                user.setLockedUntil(now.plusSeconds(lockSeconds));
            }
            users.save(user);
            log.warn("audit.auth.login.failed subject={} at={}", user.getUsername(), now);
            throw new BadCredentialsException("Invalid credentials");
        }
        user.setFailedAttempts(0);
        user.setLockedUntil(null);
        users.save(user);
        log.info("audit.auth.login.succeeded subject={} role={} at={}", user.getUsername(), user.getRole(), now);
        return issueTokens(user, now);
    }

    @Transactional
    public LoginResult refresh(String rawRefreshToken) {
        if (rawRefreshToken == null || rawRefreshToken.isBlank()) throw new BadCredentialsException("Invalid refresh token");
        RefreshToken current = refreshTokens.findByTokenHashForUpdate(hash(rawRefreshToken))
                .orElseThrow(() -> new BadCredentialsException("Invalid refresh token"));
        Instant now = Instant.now();
        if (current.getRevokedAt() != null || !current.getExpiresAt().isAfter(now)) {
            throw new BadCredentialsException("Invalid refresh token");
        }
        current.setRevokedAt(now);
        refreshTokens.save(current);
        return issueTokens(current.getUser(), now);
    }

    @Transactional
    public void logout(String rawRefreshToken) {
        if (rawRefreshToken == null || rawRefreshToken.isBlank()) return;
        refreshTokens.findByTokenHash(hash(rawRefreshToken)).ifPresent(token -> {
            if (token.getRevokedAt() == null) {
                token.setRevokedAt(Instant.now());
                refreshTokens.save(token);
            }
        });
    }

    private LoginResult issueTokens(UserAccount user, Instant now) {
        Instant expiresAt = now.plusSeconds(accessTtlSeconds);
        JwtClaimsSet.Builder claims = JwtClaimsSet.builder()
                .issuer("smart-healthcare-auth")
                .subject(user.getUsername())
                .issuedAt(now)
                .expiresAt(expiresAt)
                .id(UUID.randomUUID().toString())
                .claim("roles", List.of(user.getRole().name()));
        if (user.getPatientId() != null) claims.claim("patientId", user.getPatientId());
        String accessToken = jwtEncoder.encode(JwtEncoderParameters.from(
                JwsHeader.with(SignatureAlgorithm.RS256).keyId(keyId).build(), claims.build())).getTokenValue();

        byte[] random = new byte[32];
        RANDOM.nextBytes(random);
        String refreshTokenValue = Base64.getUrlEncoder().withoutPadding().encodeToString(random);
        RefreshToken refreshToken = new RefreshToken();
        refreshToken.setUser(user);
        refreshToken.setTokenHash(hash(refreshTokenValue));
        refreshToken.setExpiresAt(now.plusSeconds(refreshTtlSeconds));
        refreshTokens.save(refreshToken);
        return new LoginResult(accessToken, refreshTokenValue, expiresAt.getEpochSecond());
    }

    private static String hash(String token) {
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256").digest(token.getBytes(StandardCharsets.UTF_8));
            return java.util.HexFormat.of().formatHex(digest);
        } catch (java.security.NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 is unavailable", e);
        }
    }

    public record LoginResult(String accessToken, String refreshToken, long expiresAt) {}
}
