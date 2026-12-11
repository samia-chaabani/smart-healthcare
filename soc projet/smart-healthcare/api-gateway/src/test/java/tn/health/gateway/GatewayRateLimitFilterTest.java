package tn.health.gateway;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class GatewayRateLimitFilterTest {

    @Test
    void enforcesPerKeyWindowAndResetsForTheNextWindow() {
        GatewayRateLimitFilter filter = new GatewayRateLimitFilter();
        for (int request = 0; request < 2; request++) {
            assertTrue(filter.allow("user:p001", 10, 2));
        }
        assertFalse(filter.allow("user:p001", 10, 2));
        assertTrue(filter.allow("user:p001", 11, 2));
    }
}
