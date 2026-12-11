package tn.health.dashboard.security;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import java.util.Map;

import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(properties = "internal.service-key=test-internal-key")
@AutoConfigureMockMvc
class DashboardIdentityGraphQlTest {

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

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Test
    void systemRoleCanRunOrchestratorMutationsWithoutPatientIdentity() throws Exception {
        Map<String, Object> vital = Map.of(
                "heartRate", 155,
                "spo2", 88,
                "temperature", 38.2,
                "systolic", 145,
                "diastolic", 92);
        Map<String, Object> alertInput = Map.of(
                "patientId", "P001",
                "type", "CARDIAC_ARREST_RISK",
                "severity", "CRITICAL",
                "message", "Critical vital signs",
                "vital", vital);
        JsonNode alertResponse = executeGraphQl(RECORD_ALERT, alertInput, "SYSTEM");
        String alertId = alertResponse.path("data").path("recordAlert").path("id").asText();

        Map<String, Object> interventionInput = Map.of(
                "patientId", "P001",
                "alertId", alertId,
                "insuranceCovered", false,
                "status", "AMBULANCE_SANS_COUVERTURE");
        JsonNode response = executeGraphQl(CREATE_INTERVENTION, interventionInput, "SYSTEM");

        JsonNode intervention = response.path("data").path("createIntervention");
        org.junit.jupiter.api.Assertions.assertTrue(intervention.path("id").asText().startsWith("INT-"));
        org.junit.jupiter.api.Assertions.assertEquals("P001", intervention.path("patient").path("id").asText());
        org.junit.jupiter.api.Assertions.assertEquals(alertId, intervention.path("alert").path("id").asText());
        org.junit.jupiter.api.Assertions.assertEquals(155, intervention.path("latestVitals").path("heartRate").asInt());
    }

    @Test
    void missingRoleIsRejectedInsteadOfFailingOnNullGraphQlContext() throws Exception {
        Map<String, Object> alertInput = Map.of(
                "patientId", "P001",
                "type", "TEST",
                "severity", "LOW",
                "message", "Missing caller role");

        mockMvc.perform(post("/graphql")
                        .header("X-Internal-Key", "test-internal-key")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "query", RECORD_ALERT,
                                "variables", Map.of("input", alertInput)))))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Forbidden")))
                .andExpect(jsonPath("$.errors[0].extensions.classification").value("FORBIDDEN"));
    }

    private JsonNode executeGraphQl(String query, Map<String, Object> input, String role) throws Exception {
        MvcResult result = mockMvc.perform(post("/graphql")
                        .header("X-Internal-Key", "test-internal-key")
                        .header("X-User-Roles", role)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "query", query,
                                "variables", Map.of("input", input)))))
                .andExpect(status().isOk())
                .andReturn();
        JsonNode response = objectMapper.readTree(result.getResponse().getContentAsString());
        org.junit.jupiter.api.Assertions.assertFalse(response.has("errors"), response.toString());
        return response;
    }
}
