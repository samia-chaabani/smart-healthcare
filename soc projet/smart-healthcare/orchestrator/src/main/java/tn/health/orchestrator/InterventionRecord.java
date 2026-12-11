package tn.health.orchestrator;

import lombok.Data;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

@Data
public class InterventionRecord {
    private String id;
    private String createdAt;
    private String patientId;
    private String patientName;
    private String alertType;
    private String severity;
    private String message;
    private String status;
    private boolean insuranceCovered;
    private Integer reimbursementRate;
    private String appointmentId;
    private String ambulanceId;
    private List<StepLog> steps = new ArrayList<>();
    /** Fiche d'intervention enrichie renvoyée par le tableau de bord GraphQL. */
    private Map<String, Object> sheet;

    public void step(String step, String protocol, boolean success, String detail) {
        steps.add(new StepLog(step, protocol, success, detail));
    }
}
