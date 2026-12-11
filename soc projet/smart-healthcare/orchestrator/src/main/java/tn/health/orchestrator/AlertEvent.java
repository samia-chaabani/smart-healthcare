package tn.health.orchestrator;

/** Alerte critique reçue de la centrale de télémétrie (gRPC). */
public record AlertEvent(String alertId, String patientId, String type, String severity, String message,
                         int heartRate, int spo2, double temperature, int systolic, int diastolic, long timestamp) {}
