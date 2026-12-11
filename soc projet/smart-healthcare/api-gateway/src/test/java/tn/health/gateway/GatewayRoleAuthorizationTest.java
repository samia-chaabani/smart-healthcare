package tn.health.gateway;

import org.junit.jupiter.api.Test;
import org.springframework.security.core.GrantedAuthority;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

class GatewayRoleAuthorizationTest {

    @Test
    void onlyKnownUserRolesBecomeAuthorities() {
        List<String> authorities = GatewaySecurityConfiguration.roleAuthorities(
                        List.of("PATIENT", "SERVICE", "ADMIN", "UNTRUSTED"))
                .stream().map(GrantedAuthority::getAuthority).toList();

        assertEquals(List.of("ROLE_PATIENT", "ROLE_ADMIN"), authorities);
    }
}
