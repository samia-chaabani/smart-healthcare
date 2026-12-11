package tn.health.gateway;

import org.springframework.cloud.gateway.filter.GatewayFilterChain;
import org.springframework.cloud.gateway.filter.GlobalFilter;
import org.springframework.core.Ordered;
import org.springframework.core.io.buffer.DataBuffer;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Mono;

import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicBoolean;

@Component
public class GatewayRateLimitFilter implements GlobalFilter, Ordered {

    private static final long WINDOW_SECONDS = 60;
    private static final int USER_LIMIT = 120;
    private static final int IP_LIMIT = 240;
    private final ConcurrentHashMap<String, Window> windows = new ConcurrentHashMap<>();

    @Override
    public Mono<Void> filter(ServerWebExchange exchange, GatewayFilterChain chain) {
        String ip = exchange.getRequest().getRemoteAddress() == null
                ? "unknown" : exchange.getRequest().getRemoteAddress().getAddress().getHostAddress();
        return exchange.getPrincipal()
                .map(principal -> principal instanceof JwtAuthenticationToken jwt ? jwt.getToken().getSubject() : "anonymous")
                .defaultIfEmpty("anonymous")
                .flatMap(user -> {
                    long window = Instant.now().getEpochSecond() / WINDOW_SECONDS;
                    if (!allow("ip:" + ip, window, IP_LIMIT)
                            || !allow("user:" + user, window, USER_LIMIT)) {
                        return rateLimited(exchange);
                    }
                    return chain.filter(exchange);
                });
    }

    boolean allow(String key, long currentWindow, int limit) {
        if (!windows.containsKey(key) && windows.size() >= 10_000) {
            windows.entrySet().removeIf(entry -> entry.getValue().window() < currentWindow - 1);
            if (windows.size() >= 10_000) return false;
        }
        AtomicBoolean allowed = new AtomicBoolean();
        windows.compute(key, (ignored, existing) -> {
            if (existing == null || existing.window() != currentWindow) {
                allowed.set(true);
                return new Window(currentWindow, 1);
            }
            if (existing.count() >= limit) return existing;
            allowed.set(true);
            return new Window(currentWindow, existing.count() + 1);
        });
        return allowed.get();
    }

    private Mono<Void> rateLimited(ServerWebExchange exchange) {
        byte[] bytes = "{\"status\":429,\"error\":\"Too Many Requests\"}".getBytes(StandardCharsets.UTF_8);
        exchange.getResponse().setStatusCode(HttpStatus.TOO_MANY_REQUESTS);
        exchange.getResponse().getHeaders().setContentType(MediaType.APPLICATION_JSON);
        DataBuffer buffer = exchange.getResponse().bufferFactory().wrap(bytes);
        return exchange.getResponse().writeWith(Mono.just(buffer));
    }

    @Override
    public int getOrder() {
        return Ordered.LOWEST_PRECEDENCE - 20;
    }

    private record Window(long window, int count) {}
}
