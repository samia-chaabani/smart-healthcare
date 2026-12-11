package tn.health.portal.security;

import org.junit.jupiter.api.Test;
import org.springframework.web.server.ResponseStatusException;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class PortalAccessControlTest {

    @Test
    void patientCanReadOnlyOwnPatientRecord() {
        PortalAccessControl.requirePatient("PATIENT", "P001", "P001");
        ResponseStatusException denied = assertThrows(ResponseStatusException.class,
                () -> PortalAccessControl.requirePatient("PATIENT", "P001", "P002"));
        assertEquals(403, denied.getStatusCode().value());
    }

    @Test
    void patientCannotListEveryPatient() {
        ResponseStatusException denied = assertThrows(ResponseStatusException.class,
                () -> PortalAccessControl.requirePatientListingRole("PATIENT"));
        assertEquals(403, denied.getStatusCode().value());
    }
}
