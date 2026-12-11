package tn.health.dashboard.model;

/** Modèles du tableau de bord (records : le mapping GraphQL se fait par nom de propriété). */
public final class Models {
    private Models() {}

    public record Patient(String id, String firstName, String lastName, int age, String service, String pathologie, String risk) {}
    public record VitalSign(String patientId, int heartRate, int spo2, double temperature, int systolic, int diastolic, String timestamp) {}
    public record Alert(String id, String patientId, String type, String severity, String message, String timestamp) {}
    public record Medication(String name, String dosage, String frequency) {}
    public record CareEvent(String id, String patientId, String type, String date, String description) {}
    public record Intervention(String id, String createdAt, String status, boolean insuranceCovered, Integer reimbursementRate,
                               String appointmentId, String ambulanceId, String patientId, String alertId) {}

    public record VitalInput(int heartRate, int spo2, double temperature, int systolic, int diastolic) {}
    public record AlertInput(String patientId, String type, String severity, String message, VitalInput vital) {}
    public record InterventionInput(String patientId, String alertId, boolean insuranceCovered, Integer reimbursementRate,
                                    String appointmentId, String ambulanceId, String status) {}
}
