package tn.health.gateway;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.cloud.gateway.filter.GatewayFilterChain;
import org.springframework.cloud.gateway.filter.GlobalFilter;
import org.springframework.core.Ordered;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Mono;

import java.util.stream.Collectors;

@Component
public class GatewayIdentityFilter implements GlobalFilter, Ordered {

    private final String internalServiceKey;
    private final String soapApiKey;

    public GatewayIdentityFilter(@Value("${internal.service-key:}") String internalServiceKey,
                                 @Value("${SOAP_API_KEY:}") String soapApiKey) {
        this.internalServiceKey = internalServiceKey;
        this.soapApiKey = soapApiKey;
    }

    @Override
    public Mono<Void> filter(ServerWebExchange exchange, GatewayFilterChain chain) {
        return exchange.getPrincipal()
                .cast(JwtAuthenticationToken.class)
                .map(JwtAuthenticationToken::getToken)
                .map(jwt -> {
                    var roleClaims = jwt.getClaimAsStringList("roles");
                    String roles = roleClaims == null ? "" : roleClaims.stream().collect(Collectors.joining(","));
                    boolean soapRoute = exchange.getRequest().getURI().getPath().startsWith("/api/soap/");
                    return exchange.mutate().request(request -> {
                        request.headers(headers -> {
                            headers.remove("X-User-Id");
                            headers.remove("X-User-Roles");
                            headers.remove("X-Patient-Id");
                            headers.remove("X-Internal-Key");
                            headers.remove("X-Api-Key");
                            headers.set("X-User-Id", jwt.getSubject());
                            headers.set("X-User-Roles", roles);
                            String patientId = jwt.getClaimAsString("patientId");
                            if (patientId != null) headers.set("X-Patient-Id", patientId);
                            if (!internalServiceKey.isBlank()) headers.set("X-Internal-Key", internalServiceKey);
                            if (soapRoute && !soapApiKey.isBlank()) headers.set("X-Api-Key", soapApiKey);
                        });
                    }).build();
                })
                .defaultIfEmpty(exchange.mutate().request(request -> request.headers(headers -> {
                    headers.remove("X-User-Id");
                    headers.remove("X-User-Roles");
                    headers.remove("X-Patient-Id");
                    headers.remove("X-Internal-Key");
                    headers.remove("X-Api-Key");
                })).build())
                .flatMap(sanitized -> chain.filter(sanitized));
    }

    @Override
    public int getOrder() {
        return 0; // Run before StripPrefix so the SOAP route is still identifiable.
    }
}
