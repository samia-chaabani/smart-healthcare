package tn.health.gateway;

import org.junit.jupiter.api.Test;
import org.springframework.cloud.gateway.filter.GatewayFilterChain;
import org.springframework.mock.http.server.reactive.MockServerHttpRequest;
import org.springframework.mock.web.server.MockServerWebExchange;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Mono;

import java.time.Instant;
import java.util.List;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class GatewayIdentityFilterTest {

    @Test
    void addsSoapApiKeyBeforeStripPrefixChangesThePath() {
        GatewayIdentityFilter filter = new GatewayIdentityFilter("internal-key", "soap-key");
        assertTrue(filter.getOrder() < 1, "Identity filtering must precede StripPrefix");

        Instant now = Instant.now();
        Jwt jwt = Jwt.withTokenValue("test-token")
                .header("alg", "RS256")
                .subject("praticien1")
                .issuedAt(now)
                .expiresAt(now.plusSeconds(60))
                .claim("roles", List.of("PRATICIEN"))
                .build();
        JwtAuthenticationToken authentication = new JwtAuthenticationToken(jwt);
        ServerWebExchange exchange = MockServerWebExchange.builder(
                        MockServerHttpRequest.post("/api/soap/ws").build())
                .principal(authentication)
                .build();
        AtomicReference<ServerWebExchange> forwardedExchange = new AtomicReference<>();
        GatewayFilterChain chain = forwarded -> {
            forwardedExchange.set(forwarded);
            return Mono.empty();
        };

        filter.filter(exchange, chain).block();

        assertNotNull(forwardedExchange.get());
        assertEquals("internal-key", forwardedExchange.get().getRequest().getHeaders().getFirst("X-Internal-Key"));
        assertEquals("soap-key", forwardedExchange.get().getRequest().getHeaders().getFirst("X-Api-Key"));
    }
}
