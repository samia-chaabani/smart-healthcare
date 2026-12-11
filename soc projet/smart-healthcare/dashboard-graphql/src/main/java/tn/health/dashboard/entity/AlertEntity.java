package tn.health.dashboard.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.Table;

import java.time.Instant;

@Entity
@Table(name = "dash_alert", indexes = @Index(name = "idx_dash_alert_patient", columnList = "patientId"))
public class AlertEntity {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @Column(nullable = false)
    private String patientId;
    private String alertType;
    private String severity;
    @Column(length = 500)
    private String message;
    private Instant createdAt;

    protected AlertEntity() {}

    public AlertEntity(String patientId, String alertType, String severity, String message, Instant createdAt) {
        this.patientId = patientId;
        this.alertType = alertType;
        this.severity = severity;
        this.message = message;
        this.createdAt = createdAt;
    }

    public Long getId() { return id; }
    public String getPatientId() { return patientId; }
    public String getAlertType() { return alertType; }
    public String getSeverity() { return severity; }
    public String getMessage() { return message; }
    public Instant getCreatedAt() { return createdAt; }
}
