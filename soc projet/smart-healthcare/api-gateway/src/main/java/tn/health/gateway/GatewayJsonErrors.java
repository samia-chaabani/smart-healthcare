package tn.health.gateway;

import org.springframework.core.io.buffer.DataBuffer;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.MediaType;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Mono;

import java.nio.charset.StandardCharsets;
import java.time.Instant;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

final class GatewayJsonErrors {
    private static final Logger log = LoggerFactory.getLogger(GatewayJsonErrors.class);

    private GatewayJsonErrors() {}

    static Mono<Void> write(ServerWebExchange exchange, int status, String error) {
        if (status == 403) {
            String path = exchange.getRequest().getURI().getPath();
            log.warn("audit.access.denied method={} path={} at={}", exchange.getRequest().getMethod(), path, Instant.now());
        }
        byte[] body = ("{\"status\":" + status + ",\"error\":\"" + error + "\"}")
                .getBytes(StandardCharsets.UTF_8);
        exchange.getResponse().setStatusCode(HttpStatusCode.valueOf(status));
        exchange.getResponse().getHeaders().setContentType(MediaType.APPLICATION_JSON);
        DataBuffer buffer = exchange.getResponse().bufferFactory().wrap(body);
        return exchange.getResponse().writeWith(Mono.just(buffer));
    }
}
