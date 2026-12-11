package tn.health.portal.security;

import org.springframework.http.HttpStatus;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.web.server.ResponseStatusException;

import java.util.Arrays;

public final class PortalAccessControl {
    private static final Logger log = LoggerFactory.getLogger(PortalAccessControl.class);

    private PortalAccessControl() {}

    public static boolean isPatient(String roles) {
        return hasRole(roles, "PATIENT");
    }

    public static void requireStaff(String roles) {
        if (roles != null && !roles.isBlank() && !hasRole(roles, "PRATICIEN") && !hasRole(roles, "ADMIN")) {
            throw forbidden();
        }
    }

    public static void requirePatient(String roles, String tokenPatientId, String requestedPatientId) {
        if (isPatient(roles) && !java.util.Objects.equals(requestedPatientId, tokenPatientId)) {
            log.warn("audit.access.denied userPatientId={} requestedPatientId={} at={}", tokenPatientId, requestedPatientId, java.time.Instant.now());
            throw forbidden();
        }
        requireStaffOrInternal(roles);
    }

    public static void requirePatientListingRole(String roles) {
        if (isPatient(roles)) {
            log.warn("audit.access.denied action=patient-list userPatientId={} at={}", "token", java.time.Instant.now());
            throw forbidden();
        }
        requireStaffOrInternal(roles);
    }

    private static void requireStaffOrInternal(String roles) {
        if (roles != null && !roles.isBlank()
                && !hasRole(roles, "PATIENT") && !hasRole(roles, "PRATICIEN") && !hasRole(roles, "ADMIN")) {
            throw forbidden();
        }
    }

    private static boolean hasRole(String roles, String role) {
        if (roles == null) return false;
        return Arrays.stream(roles.split(",")).map(String::trim).anyMatch(role::equals);
    }

    private static ResponseStatusException forbidden() {
        return new ResponseStatusException(HttpStatus.FORBIDDEN, "Forbidden");
    }
}
