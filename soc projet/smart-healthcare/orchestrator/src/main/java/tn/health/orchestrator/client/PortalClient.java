package tn.health.orchestrator.client;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

import java.util.Map;

@Component
public class PortalClient {

    private static final ParameterizedTypeReference<Map<String, Object>> MAP = new ParameterizedTypeReference<>() {};
    private final RestClient rest;

    public PortalClient(@Value("${services.portal-url}") String baseUrl,
                        @Value("${internal.service-key}") String internalKey) {
        this.rest = RestClient.builder().baseUrl(baseUrl).defaultHeader("X-Internal-Key", internalKey).build();
    }

    public Map<String, Object> patient(String id) {
        return rest.get().uri("/patients/{id}", id).retrieve().body(MAP);
    }

    public Map<String, Object> urgentAppointment(String patientId, String motif) {
        return rest.post().uri("/appointments/urgent").body(Map.of("patientId", patientId, "motif", motif)).retrieve().body(MAP);
    }

    public Map<String, Object> dispatchAmbulance(String patientId, String motif) {
        return rest.post().uri("/ambulances").body(Map.of("patientId", patientId, "motif", motif)).retrieve().body(MAP);
    }
}
