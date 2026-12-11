package tn.health.dashboard.security;

import org.springframework.graphql.server.WebGraphQlInterceptor;
import org.springframework.graphql.server.WebGraphQlRequest;
import org.springframework.graphql.server.WebGraphQlResponse;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Mono;

@Component
public class DashboardIdentityInterceptor implements WebGraphQlInterceptor {

    @Override
    public Mono<WebGraphQlResponse> intercept(WebGraphQlRequest request, Chain chain) {
        String roles = request.getHeaders().getFirst("X-User-Roles");
        String patientId = request.getHeaders().getFirst("X-Patient-Id");
        request.configureExecutionInput((input, inputBuilder) -> inputBuilder
                .graphQLContext(context -> {
                    if (roles != null) context.put("userRoles", roles);
                    if (patientId != null) context.put("patientId", patientId);
                })
                .build());
        return chain.next(request);
    }
}
