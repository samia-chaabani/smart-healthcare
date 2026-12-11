package tn.health.orchestrator.client;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

import java.util.HashMap;
import java.util.Map;

/** Client GraphQL (requêtes HTTP POST /graphql). */
@Component
public class DashboardClient {

    private static final ParameterizedTypeReference<Map<String, Object>> MAP = new ParameterizedTypeReference<>() {};

    private static final String RECORD_ALERT = """
            mutation($input: AlertInput!) { recordAlert(input: $input) { id } }""";

    private static final String CREATE_INTERVENTION = """
            mutation($input: InterventionInput!) {
              createIntervention(input: $input) {
                id status createdAt insuranceCovered reimbursementRate appointmentId ambulanceId
                patient { id firstName lastName age service pathologie risk }
                alert { id type severity message timestamp }
                latestVitals { heartRate spo2 temperature systolic diastolic timestamp }
                treatment { name dosage frequency }
              }
            }""";

    private final RestClient rest;

    public DashboardClient(@Value("${services.dashboard-url}") String baseUrl,
                           @Value("${internal.service-key}") String internalKey) {
        this.rest = RestClient.builder().baseUrl(baseUrl)
                .defaultHeader("X-Internal-Key", internalKey)
                .defaultHeader("X-User-Roles", "SYSTEM")
                .build();
    }

    public String recordAlert(Map<String, Object> input) {
        Map<String, Object> data = execute(RECORD_ALERT, input);
        return (String) ((Map<?, ?>) data.get("recordAlert")).get("id");
    }

    @SuppressWarnings("unchecked")
    public Map<String, Object> createIntervention(Map<String, Object> input) {
        return (Map<String, Object>) execute(CREATE_INTERVENTION, input).get("createIntervention");
    }

    @SuppressWarnings("unchecked")
    private Map<String, Object> execute(String query, Map<String, Object> input) {
        Map<String, Object> body = new HashMap<>();
        body.put("query", query);
        body.put("variables", Map.of("input", input));
        Map<String, Object> response = rest.post().uri("/graphql").body(body).retrieve().body(MAP);
        if (response == null || response.get("errors") != null) {
            throw new IllegalStateException("Erreur GraphQL : " + (response == null ? "réponse vide" : response.get("errors")));
        }
        return (Map<String, Object>) response.get("data");
    }
}
