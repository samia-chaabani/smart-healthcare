package tn.health.auth.web;

import com.nimbusds.jose.jwk.JWKSet;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseCookie;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;
import tn.health.auth.security.RsaKeyConfiguration;
import tn.health.auth.service.AuthService;

import java.time.Duration;
import java.util.Map;

@RestController
@RequestMapping("/auth")
@RequiredArgsConstructor
public class AuthController {

    private static final String REFRESH_COOKIE = "refresh_token";
    private final AuthService authService;
    private final RsaKeyConfiguration keyConfiguration;

    @Value("${jwt.refresh-ttl-seconds}")
    private long refreshTtlSeconds;
    @Value("${auth.refresh.secure-cookie:false}")
    private boolean secureCookie;

    @PostMapping("/login")
    public Map<String, Object> login(@RequestBody LoginRequest request,
                                     jakarta.servlet.http.HttpServletResponse response) {
        try {
            AuthService.LoginResult result = authService.login(request.username(), request.password());
            setRefreshCookie(response, result.refreshToken(), refreshTtlSeconds);
            return Map.of("accessToken", result.accessToken(), "tokenType", "Bearer", "expiresAt", result.expiresAt());
        } catch (BadCredentialsException e) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Invalid credentials");
        }
    }

    @PostMapping("/refresh")
    public Map<String, Object> refresh(
            @CookieValue(name = REFRESH_COOKIE, required = false) String refreshToken,
            jakarta.servlet.http.HttpServletResponse response) {
        try {
            AuthService.LoginResult result = authService.refresh(refreshToken);
            setRefreshCookie(response, result.refreshToken(), refreshTtlSeconds);
            return Map.of("accessToken", result.accessToken(), "tokenType", "Bearer", "expiresAt", result.expiresAt());
        } catch (BadCredentialsException e) {
            clearRefreshCookie(response);
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Invalid refresh token");
        }
    }

    @PostMapping("/logout")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void logout(@CookieValue(name = REFRESH_COOKIE, required = false) String refreshToken,
                       jakarta.servlet.http.HttpServletResponse response) {
        authService.logout(refreshToken);
        clearRefreshCookie(response);
    }

    @GetMapping("/.well-known/jwks.json")
    public Map<String, Object> jwks() {
        return new JWKSet(keyConfiguration.publicJwk()).toJSONObject(true);
    }

    private void setRefreshCookie(jakarta.servlet.http.HttpServletResponse response, String token, long maxAge) {
        response.addHeader("Set-Cookie", ResponseCookie.from(REFRESH_COOKIE, token)
                .httpOnly(true).secure(secureCookie).sameSite("Strict").path("/api/auth")
                .maxAge(Duration.ofSeconds(maxAge)).build().toString());
    }

    private void clearRefreshCookie(jakarta.servlet.http.HttpServletResponse response) {
        response.addHeader("Set-Cookie", ResponseCookie.from(REFRESH_COOKIE, "")
                .httpOnly(true).secure(secureCookie).sameSite("Strict").path("/api/auth")
                .maxAge(Duration.ZERO).build().toString());
    }

    public record LoginRequest(String username, String password) {}
}
