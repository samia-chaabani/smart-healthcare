package tn.health.gateway;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.convert.converter.Converter;
import org.springframework.http.HttpMethod;
import org.springframework.security.authentication.AbstractAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtValidators;
import org.springframework.security.oauth2.jwt.NimbusReactiveJwtDecoder;
import org.springframework.security.oauth2.jwt.ReactiveJwtDecoder;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.security.web.server.SecurityWebFilterChain;
import org.springframework.security.config.web.server.ServerHttpSecurity;
import reactor.core.publisher.Mono;

import java.util.Collection;
import java.util.List;

@Configuration
public class GatewaySecurityConfiguration {

    @Bean
    SecurityWebFilterChain gatewaySecurityFilterChain(ServerHttpSecurity http) {
        return http
                .csrf(ServerHttpSecurity.CsrfSpec::disable)
                .authorizeExchange(authorize -> authorize
                        .pathMatchers(HttpMethod.OPTIONS, "/**").permitAll()
                        .pathMatchers("/api/auth/**").permitAll()
                        .pathMatchers("/api/dashboard/**").hasAnyRole("PRATICIEN", "ADMIN")
                        .pathMatchers("/api/orchestrator/admin/**", "/api/orchestrator/supervision/**").hasRole("ADMIN")
                        .pathMatchers("/api/orchestrator/**").hasAnyRole("PRATICIEN", "ADMIN")
                        .pathMatchers("/api/soap/**").hasAnyRole("PATIENT", "PRATICIEN", "ADMIN")
                        .pathMatchers("/api/portal/**").hasAnyRole("PATIENT", "PRATICIEN", "ADMIN")
                        .anyExchange().denyAll())
                .oauth2ResourceServer(oauth -> oauth.jwt(jwt ->
                        jwt.jwtAuthenticationConverter(gatewayJwtAuthenticationConverter())))
                .exceptionHandling(errors -> errors
                        .authenticationEntryPoint((exchange, exception) ->
                                GatewayJsonErrors.write(exchange, 401, "Unauthorized"))
                        .accessDeniedHandler((exchange, exception) ->
                                GatewayJsonErrors.write(exchange, 403, "Forbidden")))
                .build();
    }

    @Bean
    ReactiveJwtDecoder reactiveJwtDecoder(
            @Value("${spring.security.oauth2.resourceserver.jwt.jwk-set-uri}") String jwkSetUri) {
        NimbusReactiveJwtDecoder decoder = NimbusReactiveJwtDecoder.withJwkSetUri(jwkSetUri).build();
        decoder.setJwtValidator(JwtValidators.createDefault());
        return decoder;
    }

    private Converter<Jwt, Mono<AbstractAuthenticationToken>> gatewayJwtAuthenticationConverter() {
        return jwt -> {
            Object rolesClaim = jwt.getClaims().get("roles");
            List<?> roles = rolesClaim instanceof Collection<?> values ? List.copyOf(values) : List.of();
            return Mono.just(new JwtAuthenticationToken(jwt, roleAuthorities(roles), jwt.getSubject()));
        };
    }

    static List<SimpleGrantedAuthority> roleAuthorities(Collection<?> roles) {
        return roles.stream()
                    .filter(String.class::isInstance)
                    .map(String.class::cast)
                    .filter(role -> List.of("PATIENT", "PRATICIEN", "ADMIN").contains(role))
                    .map(role -> new SimpleGrantedAuthority("ROLE_" + role))
                    .toList();
    }
}
